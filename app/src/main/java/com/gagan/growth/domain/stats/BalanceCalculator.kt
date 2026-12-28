package com.gagan.growth.domain.stats

object BalanceCalculator {

    data class DimensionActivity(
        val dimensionId: Long,
        val activityValue: Double
    )

    data class DimensionShare(
        val dimensionId: Long,
        val activityValue: Double,
        val share: Float
    )

    /**
     * Calculates the share of total activity per dimension.
     * Guaranteed:
     * - If total activity > 0, shares are proportional and sum to 1.0 (within float precision).
     * - If total activity == 0, each dimension gets share 0f.
     */
    fun calculateShares(activities: Map<Long, Double>): Map<Long, Float> {
        val total = activities.values.sum()
        if (total <= 0.0) {
            return activities.mapValues { 0f }
        }
        return activities.mapValues { (_, value) ->
            (value / total).toFloat()
        }
    }

    fun calculateSharesList(activities: List<DimensionActivity>): List<DimensionShare> {
        val total = activities.sumOf { it.activityValue }
        return activities.map { item ->
            val share = if (total > 0.0) (item.activityValue / total).toFloat() else 0f
            DimensionShare(
                dimensionId = item.dimensionId,
                activityValue = item.activityValue,
                share = share
            )
        }
    }
}
