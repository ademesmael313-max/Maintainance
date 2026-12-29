package com.upkeep.app.core.model.timeline

import com.upkeep.app.core.model.IntervalUnit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineGrouperTest {

    private val today = LocalDate.of(2026, 3, 12) // a Thursday

    private fun task(
        id: Long,
        dueDate: LocalDate,
        title: String = "Task $id",
    ) = TimelineTask(
        id = id,
        title = title,
        itemId = null,
        itemName = null,
        dueDate = dueDate,
        intervalValue = 1,
        intervalUnit = IntervalUnit.MONTHS,
    )

    private fun groups(tasks: List<TimelineTask>): Map<TimelineGroup, List<TimelineTask>> =
        TimelineGrouper.sections(tasks, today).associate { section -> section.group to section.tasks }

    @Test
    fun `past dates are overdue and today is this week`() {
        val grouped = groups(listOf(task(1, today.minusDays(1)), task(2, today)))

        assertEquals(listOf(1L), grouped.getValue(TimelineGroup.OVERDUE).map { it.id })
        assertEquals(listOf(2L), grouped.getValue(TimelineGroup.THIS_WEEK).map { it.id })
    }

    @Test
    fun `this week ends on the coming sunday even when today is sunday`() {
        val sunday = LocalDate.of(2026, 3, 15)
        assertEquals(sunday, TimelineGrouper.weekEnd(sunday))
        assertEquals(TimelineGroup.THIS_WEEK, TimelineGrouper.groupFor(sunday, sunday))
        assertEquals(TimelineGroup.THIS_MONTH, TimelineGrouper.groupFor(sunday.plusDays(1), sunday))
    }

    @Test
    fun `the month bucket stops at the end of the current month`() {
        val lastOfMonth = LocalDate.of(2026, 3, 31)
        assertEquals(TimelineGroup.THIS_MONTH, TimelineGrouper.groupFor(lastOfMonth, today))
        assertEquals(TimelineGroup.LATER, TimelineGrouper.groupFor(LocalDate.of(2026, 4, 1), today))
    }

    @Test
    fun `the window is ninety days and later tasks are dropped`() {
        assertEquals(LocalDate.of(2026, 6, 10), TimelineGrouper.windowEnd(today))
        assertEquals(
            TimelineGroup.LATER,
            TimelineGrouper.groupFor(today.plusDays(90), today),
        )
        assertNull(TimelineGrouper.groupFor(today.plusDays(91), today))
    }

    @Test
    fun `sections come in display order and empty ones are omitted`() {
        val sections = TimelineGrouper.sections(listOf(task(1, today.plusDays(60))), today)

        assertEquals(1, sections.size)
        assertEquals(TimelineGroup.LATER, sections.single().group)
    }

    @Test
    fun `tasks inside a section are sorted by date then title`() {
        val grouped = groups(
            listOf(
                task(1, today, title = "Zebra"),
                task(2, today, title = "Apple"),
                task(3, today.plusDays(1), title = "Mango"),
            ),
        )
        assertEquals(listOf(2L, 1L, 3L), grouped.getValue(TimelineGroup.THIS_WEEK).map { it.id })
    }

    @Test
    fun `a leap day is in this week, and the empty month bucket is skipped rather than misused`() {
        val leapToday = LocalDate.of(2028, 2, 29) // a Tuesday; the month ends the same day
        assertEquals(TimelineGroup.THIS_WEEK, TimelineGrouper.groupFor(leapToday, leapToday))
        assertEquals(
            TimelineGroup.THIS_WEEK,
            TimelineGrouper.groupFor(LocalDate.of(2028, 3, 5), leapToday), // the coming Sunday
        )
        assertEquals(
            TimelineGroup.LATER,
            TimelineGrouper.groupFor(LocalDate.of(2028, 3, 6), leapToday),
        )
    }

    @Test
    fun `the month strip covers today through the window end and counts only upcoming work`() {
        val months = TimelineGrouper.months(
            listOf(
                task(1, today.minusDays(3)), // overdue, not counted
                task(2, today),
                task(3, LocalDate.of(2026, 3, 30)),
                task(4, LocalDate.of(2026, 5, 2)),
                task(5, LocalDate.of(2026, 9, 1)), // past the window, not counted
            ),
            today,
        )

        assertEquals(
            listOf(
                TimelineMonth(java.time.YearMonth.of(2026, 3), 2),
                TimelineMonth(java.time.YearMonth.of(2026, 4), 0),
                TimelineMonth(java.time.YearMonth.of(2026, 5), 1),
                TimelineMonth(java.time.YearMonth.of(2026, 6), 0),
            ),
            months,
        )
    }

    @Test
    fun `a month with nothing due is still shown so the strip does not jump`() {
        val months = TimelineGrouper.months(emptyList(), today)
        assertEquals(4, months.size)
        assertTrue(months.all { it.taskCount == 0 })
    }
}
