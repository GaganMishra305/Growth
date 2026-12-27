package com.gagan.growth.domain.stats

import com.gagan.growth.domain.model.HeatmapMetric

object HeatLevelThresholds {
    const val ACTION_L1 = 1
    const val ACTION_L2 = 2
    const val ACTION_L3 = 3
    const val ACTION_L4 = 5

    const val MINUTES_L1 = 1
    const val MINUTES_L2 = 30
    const val MINUTES_L3 = 60
    const val MINUTES_L4 = 120
}

object HeatLevelCalculator {
    /**
     * Computes the heat level (0 to 4) for a given activity value and metric.
     * Level 0 represents no activity.
     */
    fun calculate(value: Int, metric: HeatmapMetric): Int {
        if (value <= 0) return 0
        return when (metric) {
            HeatmapMetric.ACTION_COUNT -> when {
                value >= HeatLevelThresholds.ACTION_L4 -> 4
                value >= HeatLevelThresholds.ACTION_L3 -> 3
                value >= HeatLevelThresholds.ACTION_L2 -> 2
                value >= HeatLevelThresholds.ACTION_L1 -> 1
                else -> 0
            }
            HeatmapMetric.MINUTES -> when {
                value >= HeatLevelThresholds.MINUTES_L4 -> 4
                value >= HeatLevelThresholds.MINUTES_L3 -> 3
                value >= HeatLevelThresholds.MINUTES_L2 -> 2
                value >= HeatLevelThresholds.MINUTES_L1 -> 1
                else -> 0
            }
        }
    }
}
