package com.gagan.growth.domain.usecase

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ValidateActionDateUseCaseTest {

    private val fixedClock = Clock.fixed(
        Instant.parse("2026-10-18T12:00:00Z"),
        ZoneId.of("UTC")
    )
    private val useCase = ValidateActionDateUseCase(fixedClock)
    private val today = LocalDate.of(2026, 10, 18)

    @Test
    fun testTodayIsValid() {
        val result = useCase.execute(today)
        assertTrue(result is ValidateActionDateUseCase.ValidationResult.Valid)
    }

    @Test
    fun testPastDateIsValid() {
        val yesterday = today.minusDays(1)
        val oneYearAgo = today.minusYears(1)
        assertTrue(useCase.execute(yesterday) is ValidateActionDateUseCase.ValidationResult.Valid)
        assertTrue(useCase.execute(oneYearAgo) is ValidateActionDateUseCase.ValidationResult.Valid)
        assertTrue(useCase.execute(LocalDate.of(2000, 1, 1)) is ValidateActionDateUseCase.ValidationResult.Valid)
    }

    @Test
    fun testFutureDateIsRejected() {
        val tomorrow = today.plusDays(1)
        val nextYear = today.plusYears(1)
        assertTrue(useCase.execute(tomorrow) is ValidateActionDateUseCase.ValidationResult.FutureDateNotAllowed)
        assertTrue(useCase.execute(nextYear) is ValidateActionDateUseCase.ValidationResult.FutureDateNotAllowed)
    }
}
