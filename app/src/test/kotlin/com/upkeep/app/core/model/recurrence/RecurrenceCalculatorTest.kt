package com.upkeep.app.core.model.recurrence

import com.upkeep.app.core.model.Interval
import com.upkeep.app.core.model.IntervalUnit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurrenceCalculatorTest {

    private fun completionBased(value: Int, unit: IntervalUnit, anchor: LocalDate) =
        RecurrenceSchedule(interval = Interval(value, unit), fixed = false, anchorDate = anchor)

    private fun fixed(value: Int, unit: IntervalUnit, anchor: LocalDate) =
        RecurrenceSchedule(interval = Interval(value, unit), fixed = true, anchorDate = anchor)

    @Test
    fun `31 january plus one month is 28 february`() {
        val next = RecurrenceCalculator.nextDueDate(
            schedule = completionBased(1, IntervalUnit.MONTHS, LocalDate.of(2025, 1, 31)),
            completedOn = LocalDate.of(2025, 1, 31),
        )
        assertEquals(LocalDate.of(2025, 2, 28), next)
    }

    @Test
    fun `31 january plus one month lands on 29 february in a leap year`() {
        val next = RecurrenceCalculator.nextDueDate(
            schedule = completionBased(1, IntervalUnit.MONTHS, LocalDate.of(2024, 1, 31)),
            completedOn = LocalDate.of(2024, 1, 31),
        )
        assertEquals(LocalDate.of(2024, 2, 29), next)
    }

    @Test
    fun `29 february plus one year is 28 february`() {
        val next = RecurrenceCalculator.nextDueDate(
            schedule = completionBased(1, IntervalUnit.YEARS, LocalDate.of(2024, 2, 29)),
            completedOn = LocalDate.of(2024, 2, 29),
        )
        assertEquals(LocalDate.of(2025, 2, 28), next)
    }

    @Test
    fun `a fixed series does not drift after a short month`() {
        // Anchored on the 31st. Finishing on 28 February must still put the next one on
        // 31 March, not 28 March.
        val schedule = fixed(1, IntervalUnit.MONTHS, LocalDate.of(2025, 1, 31))

        val february = RecurrenceCalculator.nextDueDate(schedule, LocalDate.of(2025, 1, 31))
        assertEquals(LocalDate.of(2025, 2, 28), february)

        val march = RecurrenceCalculator.nextDueDate(schedule, february)
        assertEquals(LocalDate.of(2025, 3, 31), march)
    }

    @Test
    fun `very late completion reschedules from the day it was done`() {
        // A weekly task last done in January 2024, completed nineteen months late. The
        // rhythm restarts from today rather than replaying nineteen months of history.
        val next = RecurrenceCalculator.nextDueDate(
            schedule = completionBased(1, IntervalUnit.WEEKS, LocalDate.of(2024, 1, 1)),
            completedOn = LocalDate.of(2025, 7, 15),
        )
        assertEquals(LocalDate.of(2025, 7, 22), next)
    }

    @Test
    fun `a fixed series lands on the next calendar occurrence after a very late completion`() {
        val schedule = fixed(1, IntervalUnit.WEEKS, LocalDate.of(2024, 1, 1))

        val next = RecurrenceCalculator.nextDueDate(schedule, LocalDate.of(2025, 6, 15))

        // Mondays, counted from the anchor: 9 June 2025 then 16 June 2025.
        assertEquals(LocalDate.of(2025, 6, 16), next)
    }

    @Test
    fun `completing early on a fixed series keeps the calendar day`() {
        val schedule = fixed(3, IntervalUnit.MONTHS, LocalDate.of(2026, 1, 1))

        val next = RecurrenceCalculator.nextDueDate(schedule, LocalDate.of(2026, 3, 20))

        assertEquals(LocalDate.of(2026, 4, 1), next)
    }

    @Test
    fun `completing on the due date moves a fixed series one interval on`() {
        val schedule = fixed(1, IntervalUnit.MONTHS, LocalDate.of(2026, 1, 31))

        val next = RecurrenceCalculator.nextDueDate(schedule, LocalDate.of(2026, 1, 31))

        assertEquals(LocalDate.of(2026, 2, 28), next)
    }

    @Test
    fun `the first due date of a completion based schedule is one interval away`() {
        val schedule = completionBased(6, IntervalUnit.MONTHS, LocalDate.of(2026, 12, 29))

        val first = RecurrenceCalculator.firstDueDate(schedule, LocalDate.of(2026, 12, 29))

        assertEquals(LocalDate.of(2027, 6, 29), first)
    }

    @Test
    fun `the first due date of a fixed schedule keeps a date that is already anchored`() {
        val schedule = fixed(1, IntervalUnit.MONTHS, LocalDate.of(2026, 1, 31))

        val first = RecurrenceCalculator.firstDueDate(schedule, LocalDate.of(2026, 3, 10))

        assertEquals(LocalDate.of(2026, 3, 31), first)
    }

    @Test
    fun `day week month and year intervals shift by the right amount`() {
        val anchor = LocalDate.of(2026, 1, 15)
        assertEquals(
            LocalDate.of(2026, 1, 22),
            RecurrenceCalculator.nextDueDate(completionBased(7, IntervalUnit.DAYS, anchor), anchor),
        )
        assertEquals(
            LocalDate.of(2026, 1, 29),
            RecurrenceCalculator.nextDueDate(completionBased(2, IntervalUnit.WEEKS, anchor), anchor),
        )
        assertEquals(
            LocalDate.of(2026, 4, 15),
            RecurrenceCalculator.nextDueDate(completionBased(3, IntervalUnit.MONTHS, anchor), anchor),
        )
        assertEquals(
            LocalDate.of(2029, 1, 15),
            RecurrenceCalculator.nextDueDate(completionBased(3, IntervalUnit.YEARS, anchor), anchor),
        )
    }

    @Test
    fun `a fixed schedule always moves forward even when completed before the anchor`() {
        val schedule = fixed(1, IntervalUnit.MONTHS, LocalDate.of(2026, 1, 31))

        val next = RecurrenceCalculator.nextDueDate(schedule, LocalDate.of(2025, 12, 1))

        assertEquals(LocalDate.of(2026, 1, 31), next)
        assertTrue(next.isAfter(LocalDate.of(2025, 12, 1)))
    }

    @Test
    fun `a decade of weekly occurrences is still found immediately`() {
        // Guards the step estimate: a series left untouched for years must not loop one week
        // at a time from the anchor.
        val schedule = fixed(1, IntervalUnit.WEEKS, LocalDate.of(2015, 1, 5))

        val next = RecurrenceCalculator.nextDueDate(schedule, LocalDate.of(2025, 6, 15))

        assertEquals(LocalDate.of(2025, 6, 16), next)
    }
}
