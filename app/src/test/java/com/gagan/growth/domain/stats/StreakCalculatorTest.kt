package com.gagan.growth.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 10, 18)

    @Test
    fun testEmptyDates() {
        val result = StreakCalculator.calculate(emptySet(), today)
        assertEquals(0, result.currentStreak)
        assertEquals(0, result.longestStreak)
    }

    @Test
    fun testSingleDayToday() {
        val dates = setOf(today)
        val result = StreakCalculator.calculate(dates, today)
        assertEquals(1, result.currentStreak)
        assertEquals(1, result.longestStreak)
    }

    @Test
    fun testSingleDayYesterday() {
        val dates = setOf(today.minusDays(1))
        val result = StreakCalculator.calculate(dates, today)
        assertEquals(1, result.currentStreak)
        assertEquals(1, result.longestStreak)
    }

    @Test
    fun testSingleDayTwoDaysAgo() {
        val dates = setOf(today.minusDays(2))
        val result = StreakCalculator.calculate(dates, today)
        assertEquals(0, result.currentStreak)
        assertEquals(1, result.longestStreak)
    }

    @Test
    fun testTodayEmptyButYesterdayActiveStreakContinues() {
        // Active on yesterday, yesterday-1, yesterday-2
        val dates = setOf(
            today.minusDays(1),
            today.minusDays(2),
            today.minusDays(3)
        )
        val result = StreakCalculator.calculate(dates, today)
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.longestStreak)
    }

    @Test
    fun testTodayActiveConsecutiveStreak() {
        val dates = setOf(
            today,
            today.minusDays(1),
            today.minusDays(2),
            today.minusDays(3),
            today.minusDays(4)
        )
        val result = StreakCalculator.calculate(dates, today)
        assertEquals(5, result.currentStreak)
        assertEquals(5, result.longestStreak)
    }

    @Test
    fun testGapBreaksCurrentStreak() {
        // Active today, yesterday, but gap at 2 days ago, then 5 days run earlier
        val dates = setOf(
            today,
            today.minusDays(1),
            // gap at minusDays(2)
            today.minusDays(3),
            today.minusDays(4),
            today.minusDays(5),
            today.minusDays(6),
            today.minusDays(7)
        )
        val result = StreakCalculator.calculate(dates, today)
        assertEquals(2, result.currentStreak)
        assertEquals(5, result.longestStreak)
    }

    @Test
    fun testBackfillClosesGap() {
        // Before backfill: gap at minusDays(2)
        val beforeBackfill = setOf(
            today,
            today.minusDays(1),
            today.minusDays(3),
            today.minusDays(4)
        )
        val beforeResult = StreakCalculator.calculate(beforeBackfill, today)
        assertEquals(2, beforeResult.currentStreak)
        assertEquals(2, beforeResult.longestStreak)

        // After backfill: user logs action on minusDays(2)
        val afterBackfill = beforeBackfill + today.minusDays(2)
        val afterResult = StreakCalculator.calculate(afterBackfill, today)
        assertEquals(5, afterResult.currentStreak)
        assertEquals(5, afterResult.longestStreak)
    }

    @Test
    fun testYearBoundaryStreak() {
        // Test crossing Dec 31 to Jan 1
        val jan1 = LocalDate.of(2026, 1, 1)
        val dates = setOf(
            LocalDate.of(2025, 12, 30),
            LocalDate.of(2025, 12, 31),
            LocalDate.of(2026, 1, 1)
        )
        val result = StreakCalculator.calculate(dates, jan1)
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.longestStreak)
    }

    @Test
    fun testLeapYearBoundaryStreak() {
        // 2024 is a leap year: Feb 28 -> Feb 29 -> Mar 1
        val mar1 = LocalDate.of(2024, 3, 1)
        val dates = setOf(
            LocalDate.of(2024, 2, 28),
            LocalDate.of(2024, 2, 29),
            LocalDate.of(2024, 3, 1)
        )
        val result = StreakCalculator.calculate(dates, mar1)
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.longestStreak)
    }
}
