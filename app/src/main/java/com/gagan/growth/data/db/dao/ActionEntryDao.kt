package com.gagan.growth.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gagan.growth.data.db.entity.ActionEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActionEntryDao {

    @Query("SELECT * FROM action_entries ORDER BY date DESC, createdAt DESC")
    fun getAll(): Flow<List<ActionEntryEntity>>

    @Query("SELECT * FROM action_entries ORDER BY date DESC, createdAt DESC")
    suspend fun getAllSync(): List<ActionEntryEntity>

    @Query("SELECT * FROM action_entries ORDER BY date DESC, createdAt DESC LIMIT :limit")
    fun getRecent(limit: Int): Flow<List<ActionEntryEntity>>

    @Query("SELECT * FROM action_entries WHERE goalId = :goalId ORDER BY date DESC, createdAt DESC")
    fun getByGoal(goalId: Long): Flow<List<ActionEntryEntity>>

    @Query("SELECT * FROM action_entries WHERE date = :date ORDER BY createdAt DESC")
    fun getForDate(date: Long): Flow<List<ActionEntryEntity>>

    @Query("SELECT * FROM action_entries WHERE date = :date ORDER BY createdAt DESC")
    suspend fun getForDateSync(date: Long): List<ActionEntryEntity>

    @Query("SELECT * FROM action_entries WHERE id = :id")
    suspend fun getById(id: Long): ActionEntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(action: ActionEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(actions: List<ActionEntryEntity>)

    @Update
    suspend fun update(action: ActionEntryEntity)

    @Delete
    suspend fun delete(action: ActionEntryEntity)

    @Query("DELETE FROM action_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT DISTINCT date FROM action_entries")
    suspend fun getDistinctActiveDates(): List<Long>

    @Query("SELECT DISTINCT date FROM action_entries WHERE goalId = :goalId")
    suspend fun getDistinctActiveDatesForGoal(goalId: Long): List<Long>

    @Query("SELECT date, COUNT(*) as actionCount, SUM(COALESCE(durationMinutes, 0)) as totalMinutes FROM action_entries GROUP BY date")
    fun getAggregatedDaySummaries(): Flow<List<DaySummary>>

    @Query("SELECT date, COUNT(*) as actionCount, SUM(COALESCE(durationMinutes, 0)) as totalMinutes FROM action_entries GROUP BY date")
    suspend fun getAggregatedDaySummariesSync(): List<DaySummary>

    @Query("SELECT date, COUNT(*) as actionCount, SUM(COALESCE(durationMinutes, 0)) as totalMinutes FROM action_entries WHERE goalId = :goalId GROUP BY date")
    fun getAggregatedDaySummariesForGoal(goalId: Long): Flow<List<DaySummary>>

    @Query("SELECT date, COUNT(*) as actionCount, SUM(COALESCE(durationMinutes, 0)) as totalMinutes FROM action_entries WHERE goalId = :goalId GROUP BY date")
    suspend fun getAggregatedDaySummariesForGoalSync(goalId: Long): List<DaySummary>

    @Query(
        """
        SELECT g.dimensionId as dimensionId, COUNT(a.id) as actionCount, SUM(COALESCE(a.durationMinutes, 0)) as totalMinutes
        FROM action_entries a
        INNER JOIN goals g ON a.goalId = g.id
        WHERE (:startDate IS NULL OR a.date >= :startDate) AND (:endDate IS NULL OR a.date <= :endDate)
        GROUP BY g.dimensionId
        """
    )
    suspend fun getDimensionActivityInWindow(startDate: Long?, endDate: Long?): List<DimensionActivitySummary>

    @Query(
        """
        SELECT a.goalId as goalId, COUNT(a.id) as actionCount, SUM(COALESCE(a.durationMinutes, 0)) as totalMinutes, SUM(COALESCE(a.units, 1)) as totalUnits
        FROM action_entries a
        WHERE (:startDate IS NULL OR a.date >= :startDate) AND (:endDate IS NULL OR a.date <= :endDate)
        GROUP BY a.goalId
        """
    )
    suspend fun getGoalActivityInWindow(startDate: Long?, endDate: Long?): List<GoalActivitySummary>

    @Query(
        """
        SELECT MAX(a.date)
        FROM action_entries a
        INNER JOIN goals g ON a.goalId = g.id
        WHERE g.dimensionId = :dimensionId
        """
    )
    suspend fun getLastActiveDateForDimension(dimensionId: Long): Long?

    @Query("SELECT MAX(date) FROM action_entries WHERE goalId = :goalId")
    suspend fun getLastActiveDateForGoal(goalId: Long): Long?

    @Query("SELECT COUNT(*) FROM action_entries")
    suspend fun getTotalCount(): Int

    @Query("DELETE FROM action_entries")
    suspend fun deleteAll()
}
