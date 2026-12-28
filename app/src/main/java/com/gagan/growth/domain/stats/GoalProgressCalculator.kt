package com.gagan.growth.domain.stats

import com.gagan.growth.domain.model.GoalType

data class GoalProgress(
    val progressRatio: Float?, // 0.0f .. 1.0f or >1.0f if exceeded, null if open without milestones
    val currentCount: Int,
    val targetCount: Int?,
    val completedMilestones: Int,
    val totalMilestones: Int,
    val totalActions: Int,
    val totalMinutes: Int,
    val daysActive: Int
)

object GoalProgressCalculator {

    fun calculate(
        type: GoalType,
        targetCount: Int?,
        totalUnits: Int,
        completedMilestones: Int,
        totalMilestones: Int,
        totalActions: Int,
        totalMinutes: Int,
        daysActive: Int
    ): GoalProgress {
        val ratio: Float? = when (type) {
            GoalType.COUNT_TARGET -> {
                if (targetCount != null && targetCount > 0) {
                    totalUnits.toFloat() / targetCount.toFloat()
                } else {
                    null
                }
            }
            GoalType.OPEN, GoalType.DEADLINE -> {
                if (totalMilestones > 0) {
                    completedMilestones.toFloat() / totalMilestones.toFloat()
                } else {
                    null
                }
            }
        }

        return GoalProgress(
            progressRatio = ratio,
            currentCount = totalUnits,
            targetCount = targetCount,
            completedMilestones = completedMilestones,
            totalMilestones = totalMilestones,
            totalActions = totalActions,
            totalMinutes = totalMinutes,
            daysActive = daysActive
        )
    }
}
