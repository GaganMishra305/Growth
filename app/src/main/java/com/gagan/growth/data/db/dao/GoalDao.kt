package com.gagan.growth.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.domain.model.GoalStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {

    @Query("SELECT * FROM goals ORDER BY createdAt DESC")
    fun getAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY createdAt DESC")
    suspend fun getAllSync(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE status IN ('ACHIEVED', 'ARCHIVED') ORDER BY COALESCE(achievedAt, createdAt) DESC")
    fun getAllAchievedOrArchived(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE dimensionId = :dimensionId ORDER BY status ASC, createdAt DESC")
    fun getByDimension(dimensionId: Long): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE status = 'ACTIVE' ORDER BY createdAt DESC")
    fun getAllActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE status = 'ACTIVE' ORDER BY createdAt DESC")
    suspend fun getAllActiveSync(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE status = 'ACHIEVED' ORDER BY achievedAt DESC")
    fun getAllAchieved(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getById(id: Long): GoalEntity?

    @Query("SELECT * FROM goals WHERE id = :id")
    fun getByIdFlow(id: Long): Flow<GoalEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(goal: GoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(goals: List<GoalEntity>)

    @Update
    suspend fun update(goal: GoalEntity)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE goals SET status = 'ACHIEVED', achievedAt = :achievedAt, achievementNote = :note WHERE id = :id")
    suspend fun markAchieved(id: Long, achievedAt: Long, note: String?)

    @Query("UPDATE goals SET status = 'ACTIVE', achievedAt = NULL, achievementNote = NULL WHERE id = :id")
    suspend fun reopen(id: Long)

    @Query("UPDATE goals SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: GoalStatus)

    @Query("SELECT COUNT(*) FROM action_entries WHERE goalId = :goalId")
    suspend fun countActionsForGoal(goalId: Long): Int

    @Query("SELECT COUNT(DISTINCT date) FROM action_entries WHERE goalId = :goalId")
    suspend fun countActiveDaysForGoal(goalId: Long): Int

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM action_entries WHERE goalId = :goalId")
    suspend fun sumMinutesForGoal(goalId: Long): Int

    @Query("SELECT COALESCE(SUM(units), 0) FROM action_entries WHERE goalId = :goalId")
    suspend fun sumUnitsForGoal(goalId: Long): Int

    @Query("DELETE FROM goals")
    suspend fun deleteAll()
}
