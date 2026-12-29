package com.upkeep.app.core.model.cost

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CostLedgerTest {

    private fun line(
        amount: Long?,
        currency: String?,
        date: LocalDate = LocalDate.of(2026, 3, 1),
        itemId: Long? = 1L,
        itemName: String? = "Boiler",
    ) = CostLedger.Line(
        itemId = itemId,
        itemName = itemName,
        date = date,
        amountMinor = amount,
        currencyCode = currency,
    )

    @Test
    fun `two currencies are never added together`() {
        val totals = CostLedger.totals(
            listOf(
                line(1500, "USD"),
                line(2500, "USD"),
                line(9000, "ETB"),
            ),
        )

        assertEquals(
            listOf(CurrencyTotal("ETB", 9000), CurrencyTotal("USD", 4000)),
            totals,
        )
    }

    @Test
    fun `a log with no cost or no currency is counted but never summed`() {
        val lines = listOf(
            line(1000, "USD"),
            line(null, "USD"),
            line(500, null),
        )

        assertEquals(listOf(CurrencyTotal("USD", 1000)), CostLedger.totals(lines))
        assertEquals(2, CostLedger.unpricedCount(lines))
    }

    @Test
    fun `per-thing totals keep each currency apart and stay alphabetical`() {
        val lines = listOf(
            line(1000, "USD", itemId = 2L, itemName = "Washing machine"),
            line(1000, "ETB", itemId = 2L, itemName = "Washing machine"),
            line(700, "USD", itemId = 1L, itemName = "boiler"),
        )

        val byItem = CostLedger.byItem(lines)

        assertEquals(listOf("boiler", "Washing machine"), byItem.map { cost -> cost.itemName })
        assertEquals(
            listOf(CurrencyTotal("USD", 700)),
            byItem.first().totals,
        )
        // Equal amounts break the tie on the code, so the order is stable between views.
        assertEquals(
            listOf(CurrencyTotal("ETB", 1000), CurrencyTotal("USD", 1000)),
            byItem.last().totals,
        )
    }

    @Test
    fun `per-year totals are newest first and split by currency inside each year`() {
        val lines = listOf(
            line(1000, "USD", date = LocalDate.of(2025, 6, 1)),
            line(2000, "ETB", date = LocalDate.of(2025, 7, 1)),
            line(3000, "USD", date = LocalDate.of(2026, 1, 1)),
        )

        val byYear = CostLedger.byYear(lines)

        assertEquals(listOf(2026, 2025), byYear.map { cost -> cost.year })
        assertEquals(listOf(CurrencyTotal("USD", 3000)), byYear.first().totals)
        assertEquals(
            listOf(CurrencyTotal("ETB", 2000), CurrencyTotal("USD", 1000)),
            byYear.last().totals,
        )
    }

    @Test
    fun `a task with no item still shows up, under its own row`() {
        val lines = listOf(line(500, "USD", itemId = null, itemName = null))

        val byItem = CostLedger.byItem(lines)

        assertEquals(1, byItem.size)
        assertEquals(0L, byItem.first().itemId)
        assertEquals(null, byItem.first().itemName)
        assertTrue(byItem.first().totals.isNotEmpty())
    }

    @Test
    fun `nothing at all is an empty ledger, not an error`() {
        assertTrue(CostLedger.totals(emptyList()).isEmpty())
        assertTrue(CostLedger.byItem(emptyList()).isEmpty())
        assertTrue(CostLedger.byYear(emptyList()).isEmpty())
    }
}
