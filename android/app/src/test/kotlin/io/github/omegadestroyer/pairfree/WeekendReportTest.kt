package io.github.omegadestroyer.pairfree

import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WeekendReportTest {
    private fun recorded(date: String) = UsageDay(date, connectedSeconds = 60)

    @Test fun hidesReportUntilFourteenDaysHaveElapsed() {
        val days = listOf(recorded("2026-12-05"), recorded("2026-12-12"))
        assertTrue(availableWeekendComparisons(days, LocalDate.parse("2026-12-18")).isEmpty())
        assertEquals(listOf(LocalDate.parse("2026-12-12")),
            availableWeekendComparisons(days, LocalDate.parse("2026-12-19")))
    }

    @Test fun requiresTwoCompletedWeekendsWithData() {
        val today = LocalDate.parse("2026-12-20")
        assertTrue(availableWeekendComparisons(listOf(recorded("2026-12-01"), recorded("2026-12-12")), today).isEmpty())
        assertTrue(availableWeekendComparisons(listOf(recorded("2026-12-05"), recorded("2026-12-19")), today).isEmpty())
        val days = listOf(recorded("2026-11-29"), recorded("2026-12-06"), recorded("2026-12-13"), recorded("2026-12-20"))
        assertEquals(listOf(LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-05")),
            availableWeekendComparisons(days, today))
    }
}
