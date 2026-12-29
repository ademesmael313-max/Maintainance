package com.upkeep.app.core.model.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozeTargetTest {

    private val today = LocalDate.of(2026, 3, 12)

    @Test
    fun `tomorrow is tomorrow for a task due today`() {
        assertEquals(
            today.plusDays(1),
            snoozeTarget(today, today, SnoozeOption.TOMORROW),
        )
    }

    @Test
    fun `snoozing a future task never moves it backwards`() {
        val dueDate = today.plusDays(20)
        val target = snoozeTarget(dueDate, today, SnoozeOption.TOMORROW)

        assertTrue(target.isAfter(dueDate))
        assertEquals(dueDate.plusDays(1), target)
    }

    @Test
    fun `a long option wins when it reaches further than the due date`() {
        assertEquals(
            today.plusDays(30),
            snoozeTarget(today.plusDays(2), today, SnoozeOption.NEXT_MONTH),
        )
    }

    @Test
    fun `an overdue task always lands in the future`() {
        val overdueByWeeks = today.minusDays(30)

        SnoozeOption.entries.forEach { option ->
            val target = snoozeTarget(overdueByWeeks, today, option)
            assertTrue("$option produced $target", target.isAfter(today))
        }
    }
}
