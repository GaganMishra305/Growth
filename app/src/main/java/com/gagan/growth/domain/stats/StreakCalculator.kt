package com.gagan.growth.domain.stats

import java.time.LocalDate

data class StreakResult(
    val currentStreak: Int,
    val longestStreak: Int
)

object StreakCalculator {

    /**
     * Calculates the current and longest streaks from a set of active dates.
     *
     * Current streak: consecutive days ending today (or yesterday if today has no activity yet) with >= 1 action.
     * Longest streak: maximum consecutive days in all recorded history.
     */
    fun calculate(activeDates: Set<LocalDate>, today: LocalDate): StreakResult {
        if (activeDates.isEmpty()) {
            return StreakResult(currentStreak = 0, longestStreak = 0)
        }

        // Calculate current streak
        val currentStreak = when {
            activeDates.contains(today) -> {
                var count = 0
                var checkDate = today
                while (activeDates.contains(checkDate)) {
                    count++
                    checkDate = checkDate.minusDays(1)
                }
                count
            }
            activeDates.contains(today.minusDays(1)) -> {
                var count = 0
                var checkDate = today.minusDays(1)
                while (activeDates.contains(checkDate)) {
                    count++
                    checkDate = checkDate.minusDays(1)
                }
                count
            }
            else -> 0
        }

        // Calculate longest streak across all distinct dates
        val sortedDates = activeDates.sorted()
        var longestStreak = 0
        var currentRun = 0
        var previousDate: LocalDate? = null

        for (date in sortedDates) {
            if (previousDate == null) {
                currentRun = 1
            } else if (date == previousDate.plusDays(1)) {
                currentRun++
            } else if (date != previousDate) {
                currentRun = 1
            }
            if (currentRun > longestStreak) {
                longestStreak = currentRun
            }
            previousDate = date
        }

        return StreakResult(
            currentStreak = currentStreak,
            longestStreak = longestStreak
        )
    }

    /**
     * Epoch day convenience overload.
     */
    fun calculateFromEpochDays(epochDays: Set<Long>, todayEpochDay: Long): StreakResult {
        val today = LocalDate.ofEpochDay(todayEpochDay)
        val activeDates = epochDays.map { LocalDate.ofEpochDay(it) }.toSet()
        return calculate(activeDates, today)
    }
}
