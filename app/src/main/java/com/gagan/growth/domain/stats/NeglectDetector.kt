package com.gagan.growth.domain.stats

import java.time.Clock
import java.time.LocalDate

data class NeglectedDimension(
    val dimensionId: Long,
    val dimensionName: String,
    val daysInactive: Long,
    val lastActiveDate: LocalDate?
)

object NeglectDetector {

    /**
     * Identifies active (non-archived) dimensions that have had zero actions in the last [thresholdDays] days.
     */
    fun findNeglected(
        activeDimensions: List<Pair<Long, String>>, // id, name
        lastActionDates: Map<Long, LocalDate?>,
        thresholdDays: Int = 7,
        clock: Clock
    ): List<NeglectedDimension> {
        val today = LocalDate.now(clock)
        val cutoffDate = today.minusDays(thresholdDays.toLong())

        val neglected = mutableListOf<NeglectedDimension>()

        for ((dimId, dimName) in activeDimensions) {
            val lastActive = lastActionDates[dimId]
            if (lastActive == null) {
                // Never active
                neglected.add(
                    NeglectedDimension(
                        dimensionId = dimId,
                        dimensionName = dimName,
                        daysInactive = Long.MAX_VALUE,
                        lastActiveDate = null
                    )
                )
            } else if (lastActive.isBefore(cutoffDate)) {
                val daysDiff = java.time.temporal.ChronoUnit.DAYS.between(lastActive, today)
                neglected.add(
                    NeglectedDimension(
                        dimensionId = dimId,
                        dimensionName = dimName,
                        daysInactive = daysDiff,
                        lastActiveDate = lastActive
                    )
                )
            }
        }

        return neglected
    }
}
