package com.gagan.growth.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.gagan.growth.data.db.dao.ActionEntryDao
import com.gagan.growth.data.db.dao.DimensionDao
import com.gagan.growth.data.db.dao.GoalDao
import com.gagan.growth.data.db.dao.MilestoneDao
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.data.db.entity.MilestoneEntity

@Database(
    entities = [
        DimensionEntity::class,
        GoalEntity::class,
        ActionEntryEntity::class,
        MilestoneEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class GrowthDatabase : RoomDatabase() {
    abstract fun dimensionDao(): DimensionDao
    abstract fun goalDao(): GoalDao
    abstract fun actionEntryDao(): ActionEntryDao
    abstract fun milestoneDao(): MilestoneDao

    companion object {
        const val DATABASE_NAME = "growth.db"
    }
}
