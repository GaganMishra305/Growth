package com.gagan.growth.domain.stats

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

data class RadarPoint(
    val x: Float,
    val y: Float
)

object ChartGeometry {

    /**
     * Computes the (x, y) coordinates for a point on a radar/spider chart.
     * @param index index of the axis (0 to totalAxes - 1)
     * @param totalAxes total number of spokes
     * @param value normalized value from 0.0f to 1.0f
     * @param centerX center X of the chart
     * @param centerY center Y of the chart
     * @param radius max radius of the chart
     */
    fun calculateRadarPoint(
        index: Int,
        totalAxes: Int,
        value: Float,
        centerX: Float,
        centerY: Float,
        radius: Float
    ): RadarPoint {
        if (totalAxes <= 0) return RadarPoint(centerX, centerY)
        // Start from top (-PI/2) and rotate clockwise
        val angle = (2.0 * Math.PI / totalAxes) * index - (Math.PI / 2.0)
        val clampedValue = value.coerceIn(0f, 1f)
        val r = radius * clampedValue
        val x = centerX + (r * cos(angle)).toFloat()
        val y = centerY + (r * sin(angle)).toFloat()
        return RadarPoint(x, y)
    }

    /**
     * Generates clean, human-readable integer axis ticks (e.g. 0, 5, 10, 15, 20).
     */
    fun calculateTicks(maxValue: Int, targetTickCount: Int = 5): List<Int> {
        if (maxValue <= 0) return listOf(0)
        val roughStep = maxValue.toDouble() / targetTickCount
        val step = when {
            roughStep <= 1 -> 1
            roughStep <= 2 -> 2
            roughStep <= 5 -> 5
            roughStep <= 10 -> 10
            roughStep <= 20 -> 20
            roughStep <= 25 -> 25
            roughStep <= 50 -> 50
            roughStep <= 100 -> 100
            else -> {
                val magnitude = 10.0.pow(kotlin.math.floor(kotlin.math.log10(roughStep))).toInt()
                val normalized = (roughStep / magnitude).toInt()
                val niceNormalized = when {
                    normalized < 2 -> 1
                    normalized < 5 -> 2
                    else -> 5
                }
                niceNormalized * magnitude
            }
        }

        val ticks = mutableListOf<Int>()
        var current = 0
        while (current <= maxValue) {
            ticks.add(current)
            current += step
        }
        if (ticks.last() < maxValue) {
            ticks.add(ticks.last() + step)
        }
        return ticks
    }

    data class StackedBarSegment(
        val key: Long,
        val value: Double,
        val startYFraction: Float,
        val endYFraction: Float
    )

    /**
     * Computes start and end fractions for stacked bar segments.
     */
    fun calculateStackedBarSegments(items: List<Pair<Long, Double>>): List<StackedBarSegment> {
        val total = items.sumOf { it.second }
        if (total <= 0.0) return emptyList()

        var currentAccumulator = 0.0
        return items.map { (key, value) ->
            val startFrac = (currentAccumulator / total).toFloat()
            currentAccumulator += value
            val endFrac = (currentAccumulator / total).toFloat()
            StackedBarSegment(
                key = key,
                value = value,
                startYFraction = startFrac,
                endYFraction = endFrac
            )
        }
    }
}
