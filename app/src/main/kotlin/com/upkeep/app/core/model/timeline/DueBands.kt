package com.upkeep.app.core.model.timeline

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How close a due date is, in the four buckets a home screen can afford to draw. */
enum class DueBand {
    OVERDUE,
    TODAY,
    TOMORROW,
    LATER,
}

/**
 * The words are the widget's, the arithmetic is here.
 *
 * A widget cannot use `stringResource`, so the choice of *which* string to show is pure logic
 * with a test, and the widget only looks the chosen string up. Comparing whole dates rather than
 * day-of-month arithmetic is what keeps "tomorrow" correct across a month end and a leap day.
 */
object DueBands {

    fun of(due: LocalDate, today: LocalDate): DueBand = when {
        due.isBefore(today) -> DueBand.OVERDUE
        due.isEqual(today) -> DueBand.TODAY
        due.isEqual(today.plusDays(1)) -> DueBand.TOMORROW
        else -> DueBand.LATER
    }

    /** Whole days a task is late; 0 when it is not late at all. */
    fun daysLate(due: LocalDate, today: LocalDate): Long =
        if (due.isBefore(today)) ChronoUnit.DAYS.between(due, today) else 0
}
