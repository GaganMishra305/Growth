package com.gagan.growth.domain.stats

import com.gagan.growth.domain.model.HeatmapMetric
import org.junit.Assert.assertEquals
import org.junit.Test

class HeatLevelTest {

    @Test
    fun testActionCountMetricThresholds() {
        // Boundary values 0, 1, 2, 3, 4, 5
        assertEquals(0, HeatLevelCalculator.calculate(0, HeatmapMetric.ACTION_COUNT))
        assertEquals(0, HeatLevelCalculator.calculate(-1, HeatmapMetric.ACTION_COUNT))
        assertEquals(1, HeatLevelCalculator.calculate(1, HeatmapMetric.ACTION_COUNT))
        assertEquals(2, HeatLevelCalculator.calculate(2, HeatmapMetric.ACTION_COUNT))
        assertEquals(3, HeatLevelCalculator.calculate(3, HeatmapMetric.ACTION_COUNT))
        assertEquals(3, HeatLevelCalculator.calculate(4, HeatmapMetric.ACTION_COUNT))
        assertEquals(4, HeatLevelCalculator.calculate(5, HeatmapMetric.ACTION_COUNT))
        assertEquals(4, HeatLevelCalculator.calculate(10, HeatmapMetric.ACTION_COUNT))
    }

    @Test
    fun testMinutesMetricThresholds() {
        // Boundary values 0, 1, 29, 30, 59, 60, 119, 120, 200
        assertEquals(0, HeatLevelCalculator.calculate(0, HeatmapMetric.MINUTES))
        assertEquals(0, HeatLevelCalculator.calculate(-5, HeatmapMetric.MINUTES))
        assertEquals(1, HeatLevelCalculator.calculate(1, HeatmapMetric.MINUTES))
        assertEquals(1, HeatLevelCalculator.calculate(29, HeatmapMetric.MINUTES))
        assertEquals(2, HeatLevelCalculator.calculate(30, HeatmapMetric.MINUTES))
        assertEquals(2, HeatLevelCalculator.calculate(59, HeatmapMetric.MINUTES))
        assertEquals(3, HeatLevelCalculator.calculate(60, HeatmapMetric.MINUTES))
        assertEquals(3, HeatLevelCalculator.calculate(119, HeatmapMetric.MINUTES))
        assertEquals(4, HeatLevelCalculator.calculate(120, HeatmapMetric.MINUTES))
        assertEquals(4, HeatLevelCalculator.calculate(240, HeatmapMetric.MINUTES))
    }
}
