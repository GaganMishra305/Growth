package com.gagan.growth.di

import android.content.Context
import androidx.room.Room
import com.gagan.growth.data.db.GrowthDatabase
import com.gagan.growth.data.db.dao.ActionEntryDao
import com.gagan.growth.data.db.dao.DimensionDao
import com.gagan.growth.data.db.dao.GoalDao
import com.gagan.growth.data.db.dao.MilestoneDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GrowthDatabase {
        return Room.databaseBuilder(
            context,
            GrowthDatabase::class.java,
            GrowthDatabase.DATABASE_NAME
        ).build()
    }

    @Provides
    fun provideDimensionDao(database: GrowthDatabase): DimensionDao = database.dimensionDao()

    @Provides
    fun provideGoalDao(database: GrowthDatabase): GoalDao = database.goalDao()

    @Provides
    fun provideActionEntryDao(database: GrowthDatabase): ActionEntryDao = database.actionEntryDao()

    @Provides
    fun provideMilestoneDao(database: GrowthDatabase): MilestoneDao = database.milestoneDao()
}
