package com.gagan.growth.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gagan.growth.data.db.dao.ActionEntryDao
import com.gagan.growth.data.db.dao.DimensionDao
import com.gagan.growth.data.db.dao.GoalDao
import com.gagan.growth.data.db.dao.MilestoneDao
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.data.db.entity.MilestoneEntity
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomDaoTest {

    private lateinit var db: GrowthDatabase
    private lateinit var dimensionDao: DimensionDao
    private lateinit var goalDao: GoalDao
    private lateinit var actionEntryDao: ActionEntryDao
    private lateinit var milestoneDao: MilestoneDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GrowthDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dimensionDao = db.dimensionDao()
        goalDao = db.goalDao()
        actionEntryDao = db.actionEntryDao()
        milestoneDao = db.milestoneDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testDimensionCRUD() = runBlocking {
        val dimension = DimensionEntity(
            name = "Education",
            colorHex = "#2F81F7",
            iconKey = "school",
            sortOrder = 1
        )
        val id = dimensionDao.insert(dimension)
        assertTrue(id > 0)

        val retrieved = dimensionDao.getById(id)
        assertNotNull(retrieved)
        assertEquals("Education", retrieved?.name)
        assertEquals("#2F81F7", retrieved?.colorHex)

        // Update
        val updated = retrieved!!.copy(name = "Higher Education")
        dimensionDao.update(updated)
        val afterUpdate = dimensionDao.getById(id)
        assertEquals("Higher Education", afterUpdate?.name)

        // Delete
        dimensionDao.delete(afterUpdate!!)
        assertNull(dimensionDao.getById(id))
    }

    @Test
    fun testUniqueDimensionNameConstraint() = runBlocking {
        val dim1 = DimensionEntity(name = "Fitness", colorHex = "#3FB950", iconKey = "fitness")
        dimensionDao.insert(dim1)

        val dim2 = DimensionEntity(name = "Fitness", colorHex = "#FFA657", iconKey = "run")
        try {
            dimensionDao.insert(dim2)
            fail("Expected exception due to unique constraint on dimension name")
        } catch (e: Exception) {
            // Success: constraint violation expected
            assertTrue(e.message?.contains("UNIQUE", ignoreCase = true) == true ||
                       e.message?.contains("constraint", ignoreCase = true) == true)
        }
    }

    @Test
    fun testCascadeDeleteDimensionCascadesToGoalsAndActions() = runBlocking {
        val dimId = dimensionDao.insert(
            DimensionEntity(name = "Animation", colorHex = "#A371F7", iconKey = "palette")
        )
        val goalId = goalDao.insert(
            GoalEntity(
                dimensionId = dimId,
                title = "Blender Course",
                type = GoalType.COUNT_TARGET,
                targetCount = 20,
                status = GoalStatus.ACTIVE
            )
        )
        val actionId = actionEntryDao.insert(
            ActionEntryEntity(
                goalId = goalId,
                date = 20000L,
                title = "Lesson 1",
                durationMinutes = 45,
                units = 1
            )
        )
        val milestoneId = milestoneDao.insert(
            MilestoneEntity(
                goalId = goalId,
                title = "Install Blender",
                isDone = true
            )
        )

        assertNotNull(dimensionDao.getById(dimId))
        assertNotNull(goalDao.getById(goalId))
        assertNotNull(actionEntryDao.getById(actionId))
        assertNotNull(milestoneDao.getById(milestoneId))

        // Deleting dimension must cascade delete goal, action, and milestone
        dimensionDao.deleteById(dimId)

        assertNull(dimensionDao.getById(dimId))
        assertNull(goalDao.getById(goalId))
        assertNull(actionEntryDao.getById(actionId))
        assertNull(milestoneDao.getById(milestoneId))
    }

    @Test
    fun testAggregationQueryPerDayTotals() = runBlocking {
        val dimId = dimensionDao.insert(
            DimensionEntity(name = "Coding", colorHex = "#2F81F7", iconKey = "code")
        )
        val goalId = goalDao.insert(
            GoalEntity(
                dimensionId = dimId,
                title = "Android Growth App",
                type = GoalType.OPEN,
                status = GoalStatus.ACTIVE
            )
        )

        val day1 = 20700L
        val day2 = 20701L

        // Day 1: 3 actions, total 100 minutes
        actionEntryDao.insert(ActionEntryEntity(goalId = goalId, date = day1, title = "A1", durationMinutes = 30))
        actionEntryDao.insert(ActionEntryEntity(goalId = goalId, date = day1, title = "A2", durationMinutes = 45))
        actionEntryDao.insert(ActionEntryEntity(goalId = goalId, date = day1, title = "A3", durationMinutes = 25))

        // Day 2: 2 actions, total 60 minutes
        actionEntryDao.insert(ActionEntryEntity(goalId = goalId, date = day2, title = "A4", durationMinutes = 20))
        actionEntryDao.insert(ActionEntryEntity(goalId = goalId, date = day2, title = "A5", durationMinutes = 40))

        val summaries = actionEntryDao.getAggregatedDaySummariesSync()
        assertEquals(2, summaries.size)

        val summaryDay1 = summaries.find { it.date == day1 }
        assertNotNull(summaryDay1)
        assertEquals(3, summaryDay1?.actionCount)
        assertEquals(100, summaryDay1?.totalMinutes)

        val summaryDay2 = summaries.find { it.date == day2 }
        assertNotNull(summaryDay2)
        assertEquals(2, summaryDay2?.actionCount)
        assertEquals(60, summaryDay2?.totalMinutes)
    }
}
