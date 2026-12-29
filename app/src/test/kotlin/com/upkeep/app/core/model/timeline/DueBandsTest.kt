package com.upkeep.app.core.model.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DueBandsTest {

    private val today = LocalDate.of(2026, 3, 2)

    @Test
    fun `yesterday is overdue, today is today`() {
        assertEquals(DueBand.OVERDUE, DueBands.of(today.minusDays(1), today))
        assertEquals(DueBand.TODAY, DueBands.of(today, today))
    }

    @Test
    fun `tomorrow across a month end`() {
        val endOfMonth = LocalDate.of(2026, 3, 31)

        assertEquals(DueBand.TOMORROW, DueBands.of(LocalDate.of(2026, 4, 1), endOfMonth))
        assertEquals(DueBand.LATER, DueBands.of(LocalDate.of(2026, 4, 2), endOfMonth))
    }

    @Test
    fun `tomorrow across a leap day`() {
        val leapEve = LocalDate.of(2028, 2, 28)

        assertEquals(DueBand.TOMORROW, DueBands.of(LocalDate.of(2028, 2, 29), leapEve))
    }

    @Test
    fun `days late counts whole days and never goes negative`() {
        assertEquals(0L, DueBands.daysLate(today, today))
        assertEquals(0L, DueBands.daysLate(today.plusDays(3), today))
        assertEquals(3L, DueBands.daysLate(today.minusDays(3), today))
    }
}
