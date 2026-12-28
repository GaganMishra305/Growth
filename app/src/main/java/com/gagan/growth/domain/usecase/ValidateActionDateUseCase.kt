package com.gagan.growth.domain.usecase

import java.time.Clock
import java.time.LocalDate

class ValidateActionDateUseCase(
    private val clock: Clock
) {
    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class FutureDateNotAllowed(val message: String = "Future dates are not allowed") : ValidationResult
    }

    fun execute(date: LocalDate): ValidationResult {
        val today = LocalDate.now(clock)
        return if (date.isAfter(today)) {
            ValidationResult.FutureDateNotAllowed()
        } else {
            ValidationResult.Valid
        }
    }

    fun execute(epochDay: Long): ValidationResult {
        return execute(LocalDate.ofEpochDay(epochDay))
    }
}
