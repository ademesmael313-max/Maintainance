package com.upkeep.app.core.model.recurrence

import com.upkeep.app.core.model.Interval
import com.upkeep.app.core.model.IntervalUnit
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * A task's repeat rule.
 *
 * [anchorDate] pins a fixed calendar schedule: every occurrence is [anchorDate] plus whole
 * multiples of [interval], so a series that starts on the 31st stays on the 31st and clamps
 * only in short months. It is ignored by completion-based schedules, which simply add the
 * interval to the day the task was actually done.
 */
data class RecurrenceSchedule(
    val interval: Interval,
    val fixed: Boolean,
    val anchorDate: LocalDate,
)

/**
 * Pure Kotlin date arithmetic: no Android, no database, no clock. Everything is passed in,
 * which is what makes the odd cases testable.
 *
 * Calendar maths uses `java.time`, whose month/year addition clamps to the last valid day:
 * 31 January plus one month is 28 February (29 February in a leap year), and 29 February
 * plus one year is 28 February. Because every occurrence is calculated from the anchor
 * rather than from the previous occurrence, clamping never accumulates into drift.
 */
object RecurrenceCalculator {

    /** The first due date for a schedule created on [from]. */
    fun firstDueDate(schedule: RecurrenceSchedule, from: LocalDate): LocalDate =
        if (schedule.fixed) {
            occurrenceOnOrAfter(schedule, from)
        } else {
            shift(from, schedule.interval, multiplier = 1L)
        }

    /**
     * The due date after the task is completed on [completedOn].
     *
     * Completion-based: [completedOn] plus the interval (a late task resets the rhythm).
     * Fixed: the next occurrence of the anchored series that is strictly after [completedOn],
     * so finishing early or late never moves the calendar day.
     */
    fun nextDueDate(schedule: RecurrenceSchedule, completedOn: LocalDate): LocalDate =
        if (schedule.fixed) {
            occurrenceAfter(schedule, completedOn)
        } else {
            shift(completedOn, schedule.interval, multiplier = 1L)
        }

    /** Occurrence [steps] of a fixed series, counting the anchor as occurrence zero. */
    fun occurrence(schedule: RecurrenceSchedule, steps: Long): LocalDate =
        shift(schedule.anchorDate, schedule.interval, steps)

    /** Smallest occurrence that is not before [from]. */
    private fun occurrenceOnOrAfter(schedule: RecurrenceSchedule, from: LocalDate): LocalDate {
        var steps = estimateSteps(schedule, from)
        while (occurrence(schedule, steps).isBefore(from)) steps++
        while (steps > 0L && !occurrence(schedule, steps - 1L).isBefore(from)) steps--
        return occurrence(schedule, steps)
    }

    /** Smallest occurrence that is strictly after [after]. */
    private fun occurrenceAfter(schedule: RecurrenceSchedule, after: LocalDate): LocalDate {
        var steps = estimateSteps(schedule, after)
        while (!occurrence(schedule, steps).isAfter(after)) steps++
        while (steps > 0L && occurrence(schedule, steps - 1L).isAfter(after)) steps--
        return occurrence(schedule, steps)
    }

    /**
     * A starting guess so a very late completion stays cheap: a weekly task finished two
     * years late is corrected in one or two steps instead of a hundred.
     */
    private fun estimateSteps(schedule: RecurrenceSchedule, target: LocalDate): Long {
        val days = ChronoUnit.DAYS.between(schedule.anchorDate, target)
        if (days <= 0L) return 0L
        val nominalDays = when (schedule.interval.unit) {
            IntervalUnit.DAYS -> schedule.interval.value.toLong()
            IntervalUnit.WEEKS -> schedule.interval.value * 7L
            IntervalUnit.MONTHS -> schedule.interval.value * 30L
            IntervalUnit.YEARS -> schedule.interval.value * 365L
        }
        return days / nominalDays.coerceAtLeast(1L)
    }

    private fun shift(date: LocalDate, interval: Interval, multiplier: Long): LocalDate {
        val amount = interval.value.toLong() * multiplier
        return when (interval.unit) {
            IntervalUnit.DAYS -> date.plusDays(amount)
            IntervalUnit.WEEKS -> date.plusWeeks(amount)
            IntervalUnit.MONTHS -> date.plusMonths(amount)
            IntervalUnit.YEARS -> date.plusYears(amount)
        }
    }
}
