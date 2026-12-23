package com.gagan.growth.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gagan.growth.data.db.entity.DimensionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DimensionDao {

    @Query("SELECT * FROM dimensions ORDER BY sortOrder ASC, createdAt ASC")
    fun getAll(): Flow<List<DimensionEntity>>

    @Query("SELECT * FROM dimensions ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllSync(): List<DimensionEntity>

    @Query("SELECT * FROM dimensions WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAt ASC")
    fun getActive(): Flow<List<DimensionEntity>>

    @Query("SELECT * FROM dimensions WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getActiveSync(): List<DimensionEntity>

    @Query("SELECT * FROM dimensions WHERE id = :id")
    suspend fun getById(id: Long): DimensionEntity?

    @Query("SELECT * FROM dimensions WHERE id = :id")
    fun getByIdFlow(id: Long): Flow<DimensionEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(dimension: DimensionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(dimensions: List<DimensionEntity>)

    @Update
    suspend fun update(dimension: DimensionEntity)

    @Delete
    suspend fun delete(dimension: DimensionEntity)

    @Query("DELETE FROM dimensions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE dimensions SET isArchived = :isArchived WHERE id = :id")
    suspend fun setArchived(id: Long, isArchived: Boolean)

    @Query("UPDATE dimensions SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("SELECT COUNT(*) FROM goals WHERE dimensionId = :dimensionId")
    suspend fun countGoalsForDimension(dimensionId: Long): Int

    @Query("SELECT COUNT(a.id) FROM action_entries a INNER JOIN goals g ON a.goalId = g.id WHERE g.dimensionId = :dimensionId")
    suspend fun countActionsForDimension(dimensionId: Long): Int

    @Query("DELETE FROM dimensions")
    suspend fun deleteAll()
}
