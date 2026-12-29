package com.upkeep.app.core.model.timeline

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** The four buckets of the Timeline, in the order they are shown. */
enum class TimelineGroup { OVERDUE, THIS_WEEK, THIS_MONTH, LATER }

data class TimelineSection(val group: TimelineGroup, val tasks: List<TimelineTask>)

/** A month in the strip, with how many upcoming tasks fall in it. */
data class TimelineMonth(val month: YearMonth, val taskCount: Int)

/**
 * How much of the work is on time. With no tasks at all there is no percentage to show, which
 * is why [percent] is nullable rather than a cheerful 100%.
 */
data class HealthScore(
    val activeTasks: Int,
    val overdueTasks: Int,
) {
    val onTimeTasks: Int get() = (activeTasks - overdueTasks).coerceAtLeast(0)
    val hasTasks: Boolean get() = activeTasks > 0
    val percent: Int?
        get() = if (!hasTasks) null else (onTimeTasks * 100) / activeTasks
}

data class TimelineSnapshot(
    val today: LocalDate,
    val sections: List<TimelineSection>,
    val months: List<TimelineMonth>,
    val health: HealthScore,
) {
    val isEmpty: Boolean get() = sections.isEmpty()
    val shownTasks: Int get() = sections.sumOf { section -> section.tasks.size }
}

/**
 * The Timeline's arithmetic, kept pure so the awkward cases are testable without a device.
 *
 * The window is today plus 90 days. "This week" ends on the coming Sunday, "this month" on the
 * last day of the current month, and everything after that is "later" — the groups mean what
 * their names say rather than being three arbitrary slices of 90 days.
 */
object TimelineGrouper {

    const val WINDOW_DAYS = 90

    fun windowEnd(today: LocalDate): LocalDate = today.plusDays(WINDOW_DAYS.toLong())

    fun weekEnd(today: LocalDate): LocalDate =
        today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    fun monthEnd(today: LocalDate): LocalDate =
        today.with(TemporalAdjusters.lastDayOfMonth())

    /** Null when the task is past the window and therefore not on the Timeline at all. */
    fun groupFor(dueDate: LocalDate, today: LocalDate): TimelineGroup? = when {
        dueDate.isAfter(windowEnd(today)) -> null
        dueDate.isBefore(today) -> TimelineGroup.OVERDUE
        !dueDate.isAfter(weekEnd(today)) -> TimelineGroup.THIS_WEEK
        !dueDate.isAfter(monthEnd(today)) -> TimelineGroup.THIS_MONTH
        else -> TimelineGroup.LATER
    }

    /** Sections in display order, each sorted by due date then title. Empty sections are dropped. */
    fun sections(tasks: List<TimelineTask>, today: LocalDate): List<TimelineSection> {
        val buckets = LinkedHashMap<TimelineGroup, MutableList<TimelineTask>>()
        tasks
            .sortedWith(compareBy({ task -> task.dueDate }, { task -> task.title }))
            .forEach { task ->
                val group = groupFor(task.dueDate, today) ?: return@forEach
                buckets.getOrPut(group) { mutableListOf() }.add(task)
            }
        return TimelineGroup.entries.mapNotNull { group ->
            buckets[group]?.let { sectionTasks -> TimelineSection(group, sectionTasks) }
        }
    }

    /**
     * The month strip. Overdue work is deliberately not counted here: the strip is about what
     * is coming, and the Overdue header already owns the past.
     */
    fun months(tasks: List<TimelineTask>, today: LocalDate): List<TimelineMonth> {
        val end = windowEnd(today)
        val counts = tasks
            .filter { task -> !task.dueDate.isBefore(today) && !task.dueDate.isAfter(end) }
            .groupingBy { task -> YearMonth.from(task.dueDate) }
            .eachCount()

        val months = mutableListOf<TimelineMonth>()
        var cursor = YearMonth.from(today)
        val last = YearMonth.from(end)
        while (!cursor.isAfter(last)) {
            months += TimelineMonth(cursor, counts[cursor] ?: 0)
            cursor = cursor.plusMonths(1)
        }
        return months
    }

    fun snapshot(tasks: List<TimelineTask>, health: HealthScore, today: LocalDate) =
        TimelineSnapshot(
            today = today,
            sections = sections(tasks, today),
            months = months(tasks, today),
            health = health,
        )
}

/** What "snooze" offers. Every option pushes a task past today, and past its own due date. */
enum class SnoozeOption(val days: Long) {
    TOMORROW(1),
    NEXT_WEEK(7),
    NEXT_MONTH(30),
}

/**
 * The date a snoozed task moves to: the later of the option's offset from today and one day
 * after the task's current due date, so snoozing never leaves a task where it was.
 */
fun snoozeTarget(dueDate: LocalDate, today: LocalDate, option: SnoozeOption): LocalDate {
    val fromToday = today.plusDays(option.days)
    val afterDue = dueDate.plusDays(1)
    return if (fromToday.isAfter(afterDue)) fromToday else afterDue
}
