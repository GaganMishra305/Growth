package com.gagan.growth.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gagan.growth.data.db.entity.MilestoneEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MilestoneDao {

    @Query("SELECT * FROM milestones WHERE goalId = :goalId ORDER BY sortOrder ASC, id ASC")
    fun getByGoal(goalId: Long): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones WHERE goalId = :goalId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByGoalSync(goalId: Long): List<MilestoneEntity>

    @Query("SELECT * FROM milestones ORDER BY goalId ASC, sortOrder ASC, id ASC")
    suspend fun getAllSync(): List<MilestoneEntity>

    @Query("SELECT * FROM milestones WHERE id = :id")
    suspend fun getById(id: Long): MilestoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(milestone: MilestoneEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(milestones: List<MilestoneEntity>)

    @Update
    suspend fun update(milestone: MilestoneEntity)

    @Delete
    suspend fun delete(milestone: MilestoneEntity)

    @Query("DELETE FROM milestones WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE milestones SET isDone = :isDone, doneAt = :doneAt WHERE id = :id")
    suspend fun setDone(id: Long, isDone: Boolean, doneAt: Long?)

    @Query("SELECT COUNT(*) FROM milestones WHERE goalId = :goalId")
    suspend fun countMilestonesForGoal(goalId: Long): Int

    @Query("SELECT COUNT(*) FROM milestones WHERE goalId = :goalId AND isDone = 1")
    suspend fun countCompletedMilestonesForGoal(goalId: Long): Int

    @Query("DELETE FROM milestones")
    suspend fun deleteAll()
}
