package com.gagan.growth.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class NeglectDetectorTest {

    private val fixedInstant = Instant.parse("2026-10-18T12:00:00Z")
    private val fixedZone = ZoneId.of("UTC")
    private val fixedClock = Clock.fixed(fixedInstant, fixedZone)
    // LocalDate today = 2026-10-18

    @Test
    fun testNeglectDetectionWithFixedClock() {
        val dimensions = listOf(
            1L to "Education",
            2L to "Fitness",
            3L to "Animation",
            4L to "D3"
        )

        // Threshold = 7 days -> cutoff is 2026-10-11
        val lastActionDates = mapOf(
            1L to LocalDate.of(2026, 10, 16), // 2 days ago -> NOT neglected
            2L to LocalDate.of(2026, 10, 12), // 6 days ago -> NOT neglected
            3L to LocalDate.of(2026, 10, 10), // 8 days ago -> NEGLECTED
            4L to null                         // Never active -> NEGLECTED
        )

        val neglected = NeglectDetector.findNeglected(
            activeDimensions = dimensions,
            lastActionDates = lastActionDates,
            thresholdDays = 7,
            clock = fixedClock
        )

        assertEquals(2, neglected.size)

        val animationNeglected = neglected.find { it.dimensionId == 3L }
        assertTrue(animationNeglected != null)
        assertEquals("Animation", animationNeglected?.dimensionName)
        assertEquals(8L, animationNeglected?.daysInactive)

        val d3Neglected = neglected.find { it.dimensionId == 4L }
        assertTrue(d3Neglected != null)
        assertEquals("D3", d3Neglected?.dimensionName)
        assertEquals(Long.MAX_VALUE, d3Neglected?.daysInactive)
    }

    @Test
    fun testNoNeglectedWhenAllActiveRecently() {
        val dimensions = listOf(
            1L to "Education",
            2L to "Fitness"
        )
        val lastActionDates = mapOf(
            1L to LocalDate.of(2026, 10, 18),
            2L to LocalDate.of(2026, 10, 15)
        )

        val neglected = NeglectDetector.findNeglected(
            activeDimensions = dimensions,
            lastActionDates = lastActionDates,
            thresholdDays = 7,
            clock = fixedClock
        )

        assertEquals(0, neglected.size)
    }
}
