package com.upkeep.app.core.report

import com.upkeep.app.core.model.cost.CurrencyTotal
import com.upkeep.app.core.model.cost.CostLedger
import java.time.LocalDate
import java.util.Locale

/** One thing, as a handover report needs it. */
data class HandoverItem(
    val name: String,
    val roomName: String? = null,
    val brand: String? = null,
    val model: String? = null,
    val serialNumber: String? = null,
    val purchaseDate: LocalDate? = null,
    val warrantyEndDate: LocalDate? = null,
    val technicianContact: String? = null,
    val notes: String? = null,
    /** Pre-formatted so the composer stays free of Android date formatting. */
    val tasks: List<HandoverTask> = emptyList(),
    val documentCount: Int = 0,
)

data class HandoverTask(
    val title: String,
    val dueDate: LocalDate,
)

data class HandoverData(
    val generatedOn: LocalDate,
    val roomCount: Int,
    val items: List<HandoverItem>,
)

/** What the user asked to be in the report. Everything defaults to yes; the screen decides. */
data class HandoverOptions(
    val includeSerials: Boolean = true,
    val includeTasks: Boolean = true,
    val includeMoney: Boolean = true,
    val includeDocuments: Boolean = true,
    val includeContacts: Boolean = true,
)

/** A titled block of finished lines. The renderer draws these; it does not invent text. */
data class ReportSection(
    val title: String,
    val lines: List<String>,
)

/**
 * Turns the household into the lines of a handover report.
 *
 * Pure Kotlin with the date formatting passed in, so "does the report leave out what the user
 * unticked?" and "does an item with no serial print an empty label?" are unit tests rather than
 * something you find out after printing.
 *
 * The composer never invents a value: an item with no serial number gets no serial line when
 * serials are included, rather than "Serial: unknown", because a report for a new owner should
 * state facts, and an absence is best shown by the line simply not being there.
 */
object HandoverComposer {

    fun compose(
        data: HandoverData,
        options: HandoverOptions,
        formatDate: (LocalDate) -> String = { date -> date.toString() },
    ): List<ReportSection> {
        val sections = mutableListOf<ReportSection>()

        sections += ReportSection(
            title = "Home",
            lines = buildList {
                add("Handover report")
                add("Generated ${formatDate(data.generatedOn)}")
                add(
                    buildString {
                        append(plural(data.items.size, "thing"))
                        append(" · ")
                        append(plural(data.roomCount, "room"))
                    },
                )
            },
        )

        sections += ReportSection(
            title = "Things",
            lines = if (data.items.isEmpty()) {
                listOf("Nothing recorded yet.")
            } else {
                buildList {
                    data.items.forEachIndexed { index, item ->
                        if (index > 0) add("")
                        add(item.name + (item.roomName?.let { room -> " — $room" } ?: ""))
                        val make = listOfNotNull(
                            item.brand?.takeIf { it.isNotBlank() }?.let { "make $it" },
                            item.model?.takeIf { it.isNotBlank() }?.let { "model $it" },
                        ).joinToString(separator = ", ")
                        if (make.isNotEmpty()) add("  $make")
                        if (options.includeSerials) {
                            item.serialNumber?.takeIf { it.isNotBlank() }?.let { serial ->
                                add("  Serial $serial")
                            }
                        }
                        val dates = buildList {
                            item.purchaseDate?.let { date -> add("bought ${formatDate(date)}") }
                            item.warrantyEndDate?.let { date ->
                                add(
                                    if (date.isBefore(data.generatedOn)) {
                                        "warranty ran out ${formatDate(date)}"
                                    } else {
                                        "warranty until ${formatDate(date)}"
                                    },
                                )
                            }
                        }
                        if (dates.isNotEmpty()) add("  " + dates.joinToString(separator = " · "))
                        if (options.includeContacts) {
                            item.technicianContact?.takeIf { it.isNotBlank() }?.let { contact ->
                                add("  Contact $contact")
                            }
                        }
                        item.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                            add("  Notes: $notes")
                        }
                    }
                }
            },
        )

        if (options.includeTasks) {
            sections += ReportSection(
                title = "Upkeep",
                lines = buildList {
                    val withTasks = data.items.filter { item -> item.tasks.isNotEmpty() }
                    if (withTasks.isEmpty()) {
                        add("No recurring upkeep is recorded.")
                    } else {
                        withTasks.forEachIndexed { index, item ->
                            if (index > 0) add("")
                            add(item.name)
                            item.tasks.forEach { task ->
                                add("  • ${task.title} — next due ${formatDate(task.dueDate)}")
                            }
                        }
                    }
                },
            )
        }

        if (options.includeDocuments) {
            sections += ReportSection(
                title = "Documents",
                lines = buildList {
                    val withDocs = data.items.filter { item -> item.documentCount > 0 }
                    if (withDocs.isEmpty()) {
                        add("No documents are attached.")
                    } else {
                        withDocs.forEach { item ->
                            add("${item.name}: ${plural(item.documentCount, "document")}")
                        }
                        add("")
                        add(
                            "Receipts and manuals stay in the app; this report is a summary, " +
                                "not a copy of them.",
                        )
                    }
                },
            )
        }

        if (options.includeMoney) {
            sections += ReportSection(
                title = "Money",
                lines = buildList {
                    val spent = data.items.associate { item -> item.name to item.spent }
                    val total = CostLedger.totalsOf(
                        data.items.flatMap { item ->
                            item.spent.map { amount ->
                                CostLedger.Amount(amount.amountMinor, amount.currencyCode)
                            }
                        },
                    )
                    if (total.isEmpty()) {
                        add("No spending is recorded.")
                    } else {
                        total.forEach { amount ->
                            add("Total spent: ${money(amount)}")
                        }
                        add("")
                        spent.forEach { (name, amounts) ->
                            amounts.forEach { amount ->
                                add("$name: ${money(amount)}")
                            }
                        }
                        if (total.size > 1) {
                            add("")
                            add("Amounts are kept per currency and are never added together.")
                        }
                    }
                },
            )
        }

        return sections
    }

    /**
     * Root locale on purpose: a report is generated on one machine and read on another, so its
     * numbers must not change shape with the device language. The currency code carries the
     * meaning; the decimals carry the amount.
     */
    private fun money(total: CurrencyTotal): String =
        total.currencyCode + " " + String.format(Locale.ROOT, "%.2f", total.amountMinor / 100.0)

    private fun plural(count: Int, noun: String): String = if (count == 1) "1 $noun" else "$count ${noun}s"
}
