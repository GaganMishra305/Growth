package com.gagan.growth.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceCalculatorTest {

    @Test
    fun testSharesSumToOne() {
        val activities = mapOf(
            1L to 10.0,
            2L to 20.0,
            3L to 30.0,
            4L to 40.0
        )
        val shares = BalanceCalculator.calculateShares(activities)

        assertEquals(4, shares.size)
        assertEquals(0.10f, shares[1L]!!, 0.001f)
        assertEquals(0.20f, shares[2L]!!, 0.001f)
        assertEquals(0.30f, shares[3L]!!, 0.001f)
        assertEquals(0.40f, shares[4L]!!, 0.001f)

        val totalShare = shares.values.sum()
        assertEquals(1.0f, totalShare, 0.001f)
    }

    @Test
    fun testZeroActivityHandling() {
        val activities = mapOf(
            1L to 0.0,
            2L to 0.0,
            3L to 0.0
        )
        val shares = BalanceCalculator.calculateShares(activities)

        assertEquals(3, shares.size)
        assertEquals(0f, shares[1L]!!, 0f)
        assertEquals(0f, shares[2L]!!, 0f)
        assertEquals(0f, shares[3L]!!, 0f)
        assertEquals(0f, shares.values.sum(), 0f)
    }

    @Test
    fun testEmptyInputHandling() {
        val shares = BalanceCalculator.calculateShares(emptyMap())
        assertEquals(0, shares.size)
    }
}
