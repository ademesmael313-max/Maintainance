package com.upkeep.app.core.model.cost

import java.time.LocalDate

/** One currency's running total. Never added to another currency's. */
data class CurrencyTotal(
    val currencyCode: String,
    val amountMinor: Long,
)

/** What one thing has cost, per currency. */
data class ItemCost(
    val itemId: Long,
    /** Null for a task that is not attached to anything. */
    val itemName: String?,
    val totals: List<CurrencyTotal>,
    /** How many completions are behind these totals, priced or not. */
    val entries: Int,
)

/** What one year has cost, per currency. */
data class YearCost(
    val year: Int,
    val totals: List<CurrencyTotal>,
    val entries: Int,
)

/**
 * Everything the app knows about spending, added up the only way that is defensible: one
 * currency at a time.
 *
 * Money arrives from service logs, each of which recorded the currency it was paid in. Two
 * currencies cannot be added without a rate, and an app with no network has no rate, so the
 * ledger never invents one — it keeps a separate total per currency and lets the screen show
 * both. A log with no cost, or no currency recorded, still counts towards the number of
 * completions but contributes to no total: "we do not know" is not zero.
 *
 * Pure Kotlin with no clock and no database, so the rules are unit tests.
 */
object CostLedger {

    /** A priced completion, reduced to exactly what a total needs. */
    data class Line(
        val itemId: Long?,
        val itemName: String?,
        val date: LocalDate,
        val amountMinor: Long?,
        val currencyCode: String?,
    ) {
        val currency: String?
            get() = currencyCode?.trim()?.takeIf { code -> code.isNotEmpty() }

        /** Counts towards a total only when both halves of the money are present. */
        val priced: Boolean
            get() = amountMinor != null && currency != null
    }

    /** Money without a date, for screens that only ask "how much". */
    data class Amount(
        val amountMinor: Long?,
        val currencyCode: String?,
    )

    /** The grand total, per currency, largest first. */
    fun totals(lines: List<Line>): List<CurrencyTotal> = totalsOf(
        lines.map { line -> Amount(line.amountMinor, line.currencyCode) },
    )

    /** The same rule without any dates: never mix codes, never count an unknown amount as zero. */
    fun totalsOf(amounts: List<Amount>): List<CurrencyTotal> = sortedTotals(
        amounts
            .filter { amount -> amount.amountMinor != null }
            .mapNotNull { amount ->
                val code = amount.currencyCode?.trim()?.takeIf { it.isNotEmpty() }
                if (code == null) null else code to (amount.amountMinor ?: 0L)
            }
            .groupBy({ (code, _) -> code }, { (_, minor) -> minor })
            .mapValues { (_, group) -> group.sum() },
    )

    /** Totals per thing, alphabetically, so the list is stable between views. */
    fun byItem(lines: List<Line>): List<ItemCost> = lines
        .groupBy { line -> line.itemId ?: 0L }
        .map { (itemId, group) ->
            ItemCost(
                itemId = itemId,
                itemName = group.firstNotNullOfOrNull { line -> line.itemName },
                totals = totals(group),
                entries = group.size,
            )
        }
        .sortedWith(
            compareBy<ItemCost> { cost -> cost.itemName?.lowercase() ?: "\uFFFF" }
                .thenBy { cost -> cost.itemId },
        )

    /** Totals per year of the completion date, newest first. */
    fun byYear(lines: List<Line>): List<YearCost> = lines
        .groupBy { line -> line.date.year }
        .map { (year, group) ->
            YearCost(year = year, totals = totals(group), entries = group.size)
        }
        .sortedByDescending { cost -> cost.year }

    /** A completion was priced but no currency was recorded: countable, not addable. */
    fun unpricedCount(lines: List<Line>): Int = lines.count { line -> !line.priced }

    private fun sortedTotals(summed: Map<String, Long>): List<CurrencyTotal> = summed
        .map { (currency, amount) -> CurrencyTotal(currency, amount) }
        .sortedWith(
            compareByDescending<CurrencyTotal> { total -> total.amountMinor }
                .thenBy { total -> total.currencyCode },
        )
}
