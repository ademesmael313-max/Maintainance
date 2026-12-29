package com.upkeep.app.core.model.batch

import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.core.model.cost.CurrencyTotal
import com.upkeep.app.core.model.timeline.TimelineTask
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchPlannerTest {

    private val today = LocalDate.of(2026, 3, 2)

    private fun task(
        id: Long,
        title: String,
        due: LocalDate,
        itemId: Long? = 1L,
        itemName: String? = "Boiler",
        part: String? = null,
        cost: Long? = null,
        currency: String? = null,
    ) = TimelineTask(
        id = id,
        title = title,
        itemId = itemId,
        itemName = itemName,
        dueDate = due,
        intervalValue = 3,
        intervalUnit = IntervalUnit.MONTHS,
        estimatedCostMinor = cost,
        currencyCode = currency,
        partSize = part,
    )

    @Test
    fun `work inside the window is planned and work after it is not`() {
        val plan = BatchPlanner.plan(
            tasks = listOf(
                task(1, "Flush the system", today.plusDays(3)),
                task(2, "Replace the anode", today.plusDays(8)),
            ),
            today = today,
        )

        assertEquals(1, plan.taskCount)
        assertEquals(listOf("Flush the system"), plan.groups.single().tasks.map { it.title })
    }

    @Test
    fun `overdue work is still work`() {
        val plan = BatchPlanner.plan(
            tasks = listOf(task(1, "Clean the filter", today.minusDays(20))),
            today = today,
        )

        assertEquals(1, plan.taskCount)
    }

    @Test
    fun `the parts list is combined across jobs and de-duplicated`() {
        val plan = BatchPlanner.plan(
            tasks = listOf(
                task(1, "Filter change", today, itemId = 1L, itemName = "Boiler", part = "XWF filter"),
                task(2, "Second filter", today, itemId = 2L, itemName = "Washer", part = "xwf FILTER"),
                task(3, "Descale", today, itemId = 2L, itemName = "Washer", part = "Descaler"),
            ),
            today = today,
        )

        // One entry across the whole plan ("xwf FILTER" folded into "XWF filter"), first
        // spelling kept, and the same rule inside a group.
        assertEquals(listOf("Descaler", "XWF filter"), plan.parts)
        assertEquals(
            listOf("Descaler", "xwf FILTER"),
            plan.groups.first { group -> group.itemName == "Washer" }.parts,
        )
    }

    @Test
    fun `groups are ordered by when their first job is due`() {
        val plan = BatchPlanner.plan(
            tasks = listOf(
                task(1, "Later job", today.plusDays(4), itemId = 2L, itemName = "Washer"),
                task(2, "Sooner job", today, itemId = 1L, itemName = "Boiler"),
            ),
            today = today,
        )

        assertEquals(listOf("Boiler", "Washer"), plan.groups.map { it.itemName })
    }

    @Test
    fun `estimates are summed per currency and never across them`() {
        val plan = BatchPlanner.plan(
            tasks = listOf(
                task(1, "A", today, cost = 1000, currency = "USD"),
                task(2, "B", today, cost = 500, currency = "USD"),
                task(3, "C", today, cost = 7000, currency = "ETB"),
                task(4, "D", today, cost = 900, currency = null),
            ),
            today = today,
        )

        assertEquals(
            listOf(CurrencyTotal("ETB", 7000), CurrencyTotal("USD", 1500)),
            plan.costs,
        )
    }

    @Test
    fun `a task with no thing still gets a group`() {
        val plan = BatchPlanner.plan(
            tasks = listOf(task(1, "Clear the gutters", today, itemId = null, itemName = null)),
            today = today,
        )

        assertEquals(1, plan.groups.size)
        assertEquals(null, plan.groups.single().itemName)
    }

    @Test
    fun `nothing due is an empty plan, not a failure`() {
        val plan = BatchPlanner.plan(tasks = emptyList(), today = today)

        assertTrue(plan.isEmpty)
        assertTrue(plan.parts.isEmpty())
        assertTrue(plan.groups.isEmpty())
    }
}
