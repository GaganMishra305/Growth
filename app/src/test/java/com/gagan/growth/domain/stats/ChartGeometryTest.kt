package com.gagan.growth.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChartGeometryTest {

    @Test
    fun testRadarPointGeometry() {
        val centerX = 100f
        val centerY = 100f
        val radius = 50f

        // Top point (index 0, total 4): angle = -PI/2 -> (centerX, centerY - radius)
        val topPoint = ChartGeometry.calculateRadarPoint(0, 4, 1.0f, centerX, centerY, radius)
        assertEquals(centerX, topPoint.x, 0.01f)
        assertEquals(centerY - radius, topPoint.y, 0.01f)

        // Right point (index 1, total 4): angle = 0 -> (centerX + radius, centerY)
        val rightPoint = ChartGeometry.calculateRadarPoint(1, 4, 1.0f, centerX, centerY, radius)
        assertEquals(centerX + radius, rightPoint.x, 0.01f)
        assertEquals(centerY, rightPoint.y, 0.01f)

        // Half radius
        val halfTop = ChartGeometry.calculateRadarPoint(0, 4, 0.5f, centerX, centerY, radius)
        assertEquals(centerX, halfTop.x, 0.01f)
        assertEquals(centerY - (radius * 0.5f), halfTop.y, 0.01f)
    }

    @Test
    fun testTickGeneration() {
        val ticks1 = ChartGeometry.calculateTicks(10, 5)
        assertEquals(0, ticks1.first())
        assertTrue(ticks1.last() >= 10)
        // Verify ticks are strictly increasing
        for (i in 1 until ticks1.size) {
            assertTrue(ticks1[i] > ticks1[i - 1])
        }

        val ticks2 = ChartGeometry.calculateTicks(100, 5)
        assertEquals(0, ticks2.first())
        assertTrue(ticks2.last() >= 100)

        val ticksZero = ChartGeometry.calculateTicks(0)
        assertEquals(listOf(0), ticksZero)
    }

    @Test
    fun testStackedBarSegments() {
        val items = listOf(
            1L to 20.0,
            2L to 30.0,
            3L to 50.0
        )
        val segments = ChartGeometry.calculateStackedBarSegments(items)
        assertEquals(3, segments.size)

        // Segment 1: 0.0 to 0.2
        assertEquals(0.0f, segments[0].startYFraction, 0.001f)
        assertEquals(0.2f, segments[0].endYFraction, 0.001f)

        // Segment 2: 0.2 to 0.5
        assertEquals(0.2f, segments[1].startYFraction, 0.001f)
        assertEquals(0.5f, segments[1].endYFraction, 0.001f)

        // Segment 3: 0.5 to 1.0
        assertEquals(0.5f, segments[2].startYFraction, 0.001f)
        assertEquals(1.0f, segments[2].endYFraction, 0.001f)
    }

    @Test
    fun testStackedBarZeroTotal() {
        val items = listOf(
            1L to 0.0,
            2L to 0.0
        )
        val segments = ChartGeometry.calculateStackedBarSegments(items)
        assertTrue(segments.isEmpty())
    }
}
