package com.gagan.growth.data.repo

import com.gagan.growth.data.db.dao.ActionEntryDao
import com.gagan.growth.data.db.dao.DaySummary
import com.gagan.growth.data.db.dao.DimensionActivitySummary
import com.gagan.growth.data.db.dao.DimensionDao
import com.gagan.growth.data.db.dao.GoalActivitySummary
import com.gagan.growth.data.db.dao.GoalDao
import com.gagan.growth.data.db.dao.MilestoneDao
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.data.db.entity.MilestoneEntity
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import com.gagan.growth.domain.stats.GoalProgress
import com.gagan.growth.domain.stats.GoalProgressCalculator
import com.gagan.growth.domain.stats.StreakCalculator
import com.gagan.growth.domain.stats.StreakResult
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GrowthRepository @Inject constructor(
    private val dimensionDao: DimensionDao,
    private val goalDao: GoalDao,
    private val actionEntryDao: ActionEntryDao,
    private val milestoneDao: MilestoneDao,
    private val clock: Clock
) {
    // Dimension operations
    fun getAllDimensions(): Flow<List<DimensionEntity>> = dimensionDao.getAll()

    fun getActiveDimensions(): Flow<List<DimensionEntity>> = dimensionDao.getActive()

    suspend fun getDimensionById(id: Long): DimensionEntity? = dimensionDao.getById(id)

    suspend fun insertDimension(dimension: DimensionEntity): Long = dimensionDao.insert(dimension)

    suspend fun updateDimension(dimension: DimensionEntity) = dimensionDao.update(dimension)

    suspend fun deleteDimension(id: Long) = dimensionDao.deleteById(id)

    suspend fun setDimensionArchived(id: Long, isArchived: Boolean) = dimensionDao.setArchived(id, isArchived)

    suspend fun updateDimensionSortOrder(id: Long, sortOrder: Int) = dimensionDao.updateSortOrder(id, sortOrder)

    suspend fun countGoalsForDimension(dimensionId: Long): Int = dimensionDao.countGoalsForDimension(dimensionId)

    suspend fun countActionsForDimension(dimensionId: Long): Int = dimensionDao.countActionsForDimension(dimensionId)

    suspend fun getLastActiveDateForDimension(dimensionId: Long): Long? =
        actionEntryDao.getLastActiveDateForDimension(dimensionId)

    // Goal operations
    fun getAllGoals(): Flow<List<GoalEntity>> = goalDao.getAll()

    fun getGoalsByDimension(dimensionId: Long): Flow<List<GoalEntity>> = goalDao.getByDimension(dimensionId)

    fun getAllActiveGoals(): Flow<List<GoalEntity>> = goalDao.getAllActive()

    fun getAllAchievedGoals(): Flow<List<GoalEntity>> = goalDao.getAllAchieved()

    fun getAllAchievedOrArchivedGoals(): Flow<List<GoalEntity>> = goalDao.getAllAchievedOrArchived()

    suspend fun getGoalById(id: Long): GoalEntity? = goalDao.getById(id)

    suspend fun insertGoal(goal: GoalEntity): Long = goalDao.insert(goal)

    suspend fun updateGoal(goal: GoalEntity) = goalDao.update(goal)

    suspend fun deleteGoal(id: Long) = goalDao.deleteById(id)

    suspend fun markGoalAchieved(id: Long, note: String?) {
        val now = System.currentTimeMillis()
        goalDao.markAchieved(id, now, note)
    }

    suspend fun reopenGoal(id: Long) = goalDao.reopen(id)

    suspend fun setGoalArchived(id: Long, isArchived: Boolean) {
        val newStatus = if (isArchived) GoalStatus.ARCHIVED else GoalStatus.ACTIVE
        goalDao.setStatus(id, newStatus)
    }

    suspend fun getGoalProgress(goalId: Long): GoalProgress? {
        val goal = goalDao.getById(goalId) ?: return null
        val totalActions = goalDao.countActionsForGoal(goalId)
        val totalMinutes = goalDao.sumMinutesForGoal(goalId)
        val totalUnits = goalDao.sumUnitsForGoal(goalId)
        val daysActive = goalDao.countActiveDaysForGoal(goalId)
        val totalMilestones = milestoneDao.countMilestonesForGoal(goalId)
        val completedMilestones = milestoneDao.countCompletedMilestonesForGoal(goalId)

        return GoalProgressCalculator.calculate(
            type = goal.type,
            targetCount = goal.targetCount,
            totalUnits = totalUnits,
            completedMilestones = completedMilestones,
            totalMilestones = totalMilestones,
            totalActions = totalActions,
            totalMinutes = totalMinutes,
            daysActive = daysActive
        )
    }

    // Action operations
    fun getAllActions(): Flow<List<ActionEntryEntity>> = actionEntryDao.getAll()

    fun getRecentActions(limit: Int): Flow<List<ActionEntryEntity>> = actionEntryDao.getRecent(limit)

    fun getActionsByGoal(goalId: Long): Flow<List<ActionEntryEntity>> = actionEntryDao.getByGoal(goalId)

    fun getActionsForDate(date: Long): Flow<List<ActionEntryEntity>> = actionEntryDao.getForDate(date)

    suspend fun getActionById(id: Long): ActionEntryEntity? = actionEntryDao.getById(id)

    suspend fun insertAction(action: ActionEntryEntity): Long = actionEntryDao.insert(action)

    suspend fun updateAction(action: ActionEntryEntity) = actionEntryDao.update(action)

    suspend fun deleteAction(id: Long) = actionEntryDao.deleteById(id)

    fun getAggregatedDaySummaries(): Flow<List<DaySummary>> = actionEntryDao.getAggregatedDaySummaries()

    fun getAggregatedDaySummariesForGoal(goalId: Long): Flow<List<DaySummary>> =
        actionEntryDao.getAggregatedDaySummariesForGoal(goalId)

    suspend fun getStreakStats(): StreakResult {
        val epochDays = actionEntryDao.getDistinctActiveDates().toSet()
        val todayEpochDay = LocalDate.now(clock).toEpochDay()
        return StreakCalculator.calculateFromEpochDays(epochDays, todayEpochDay)
    }

    suspend fun getDimensionActivityInWindow(
        startDate: Long?,
        endDate: Long?
    ): List<DimensionActivitySummary> = actionEntryDao.getDimensionActivityInWindow(startDate, endDate)

    suspend fun getGoalActivityInWindow(
        startDate: Long?,
        endDate: Long?
    ): List<GoalActivitySummary> = actionEntryDao.getGoalActivityInWindow(startDate, endDate)

    // Milestone operations
    fun getMilestonesByGoal(goalId: Long): Flow<List<MilestoneEntity>> = milestoneDao.getByGoal(goalId)

    suspend fun insertMilestone(milestone: MilestoneEntity): Long = milestoneDao.insert(milestone)

    suspend fun updateMilestone(milestone: MilestoneEntity) = milestoneDao.update(milestone)

    suspend fun deleteMilestone(id: Long) = milestoneDao.deleteById(id)

    suspend fun setMilestoneDone(id: Long, isDone: Boolean) {
        val doneAt = if (isDone) System.currentTimeMillis() else null
        milestoneDao.setDone(id, isDone, doneAt)
    }

    // Clear all for testing / reset
    suspend fun clearAllData() {
        actionEntryDao.deleteAll()
        milestoneDao.deleteAll()
        goalDao.deleteAll()
        dimensionDao.deleteAll()
    }
}
