package com.gagan.growth.domain.stats

import com.gagan.growth.domain.model.GoalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalProgressCalculatorTest {

    @Test
    fun testCountTargetProgress() {
        val progress = GoalProgressCalculator.calculate(
            type = GoalType.COUNT_TARGET,
            targetCount = 30,
            totalUnits = 15,
            completedMilestones = 0,
            totalMilestones = 0,
            totalActions = 15,
            totalMinutes = 300,
            daysActive = 10
        )
        assertEquals(0.5f, progress.progressRatio!!, 0.001f)
        assertEquals(15, progress.currentCount)
        assertEquals(30, progress.targetCount)
    }

    @Test
    fun testCountTargetExceeded() {
        val progress = GoalProgressCalculator.calculate(
            type = GoalType.COUNT_TARGET,
            targetCount = 20,
            totalUnits = 25,
            completedMilestones = 0,
            totalMilestones = 0,
            totalActions = 25,
            totalMinutes = 500,
            daysActive = 12
        )
        assertEquals(1.25f, progress.progressRatio!!, 0.001f)
    }

    @Test
    fun testOpenGoalWithMilestones() {
        val progress = GoalProgressCalculator.calculate(
            type = GoalType.OPEN,
            targetCount = null,
            totalUnits = 5,
            completedMilestones = 3,
            totalMilestones = 4,
            totalActions = 5,
            totalMinutes = 120,
            daysActive = 4
        )
        assertEquals(0.75f, progress.progressRatio!!, 0.001f)
        assertEquals(3, progress.completedMilestones)
        assertEquals(4, progress.totalMilestones)
    }

    @Test
    fun testOpenGoalWithoutMilestonesReturnsNullRatio() {
        val progress = GoalProgressCalculator.calculate(
            type = GoalType.OPEN,
            targetCount = null,
            totalUnits = 10,
            completedMilestones = 0,
            totalMilestones = 0,
            totalActions = 10,
            totalMinutes = 200,
            daysActive = 7
        )
        assertNull(progress.progressRatio)
        assertEquals(10, progress.totalActions)
        assertEquals(7, progress.daysActive)
    }

    @Test
    fun testDeadlineGoalWithMilestones() {
        val progress = GoalProgressCalculator.calculate(
            type = GoalType.DEADLINE,
            targetCount = null,
            totalUnits = 8,
            completedMilestones = 2,
            totalMilestones = 5,
            totalActions = 8,
            totalMinutes = 160,
            daysActive = 6
        )
        assertEquals(0.40f, progress.progressRatio!!, 0.001f)
    }
}
