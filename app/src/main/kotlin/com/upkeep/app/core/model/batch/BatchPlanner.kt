package com.upkeep.app.core.model.batch

import com.upkeep.app.core.model.cost.CostLedger
import com.upkeep.app.core.model.cost.CurrencyTotal
import com.upkeep.app.core.model.timeline.TimelineTask
import java.time.LocalDate

/** The work for one thing, and the parts it will need. */
data class BatchGroup(
    val itemId: Long?,
    val itemName: String?,
    val tasks: List<TimelineTask>,
    val parts: List<String>,
    val costs: List<CurrencyTotal>,
)

/**
 * One weekend's worth of upkeep. [parts] is the combined shopping list: every distinct part
 * across every group, in the order the work is due, with the spelling the user first used.
 */
data class BatchPlan(
    val groups: List<BatchGroup>,
    val parts: List<String>,
    val costs: List<CurrencyTotal>,
    val taskCount: Int,
) {
    val isEmpty: Boolean get() = taskCount == 0
}

/**
 * Turns the next seven days of tasks into a plan: grouped by the thing they belong to, with one
 * list of parts for the whole morning rather than one per job.
 *
 * Overdue work is included — it is still work, and leaving it out would produce a Saturday plan
 * that quietly ignores the thing that has been waiting three weeks. Work due after the window is
 * excluded, because a shopping list for next month is not a shopping list.
 *
 * Pure Kotlin: the window, the ordering and the de-duplication are all unit tests, and the same
 * planner feeds both the screen and the text the user shares.
 */
object BatchPlanner {

    const val DEFAULT_WINDOW_DAYS = 7

    fun plan(
        tasks: List<TimelineTask>,
        today: LocalDate,
        windowDays: Int = DEFAULT_WINDOW_DAYS,
    ): BatchPlan {
        val end = today.plusDays(windowDays.toLong().coerceAtLeast(0))
        val due = tasks
            .filter { task -> !task.dueDate.isAfter(end) }
            .sortedWith(compareBy<TimelineTask> { task -> task.dueDate }.thenBy { task -> task.title })

        if (due.isEmpty()) {
            return BatchPlan(groups = emptyList(), parts = emptyList(), costs = emptyList(), taskCount = 0)
        }

        val groups = due
            .groupBy { task -> task.itemId }
            .map { (itemId, group) ->
                BatchGroup(
                    itemId = itemId,
                    itemName = group.firstNotNullOfOrNull { task -> task.itemName },
                    tasks = group,
                    parts = distinctParts(group),
                    costs = costsOf(group),
                )
            }
            .sortedWith(
                compareBy<BatchGroup> { group -> group.tasks.first().dueDate }
                    .thenBy { group -> group.itemName?.lowercase() ?: "\uFFFF" },
            )

        return BatchPlan(
            groups = groups,
            parts = distinctParts(due),
            costs = costsOf(due),
            taskCount = due.size,
        )
    }

    /** "XWF" and "xwf" are the same filter; the first spelling wins so the list stays readable. */
    private fun distinctParts(tasks: List<TimelineTask>): List<String> {
        val seen = mutableSetOf<String>()
        val parts = mutableListOf<String>()
        tasks.forEach { task ->
            val part = task.partSize?.trim().orEmpty()
            if (part.isNotEmpty() && seen.add(part.lowercase())) {
                parts += part
            }
        }
        return parts
    }

    private fun costsOf(tasks: List<TimelineTask>): List<CurrencyTotal> = CostLedger.totalsOf(
        tasks.map { task -> CostLedger.Amount(task.estimatedCostMinor, task.currencyCode) },
    )
}
