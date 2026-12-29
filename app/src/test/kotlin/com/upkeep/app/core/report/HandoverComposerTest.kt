package com.upkeep.app.core.report

import com.upkeep.app.core.model.cost.CurrencyTotal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandoverComposerTest {

    private val today = LocalDate.of(2026, 3, 2)

    private fun item(
        name: String = "Boiler",
        serial: String? = "SN-1",
        warranty: LocalDate? = LocalDate.of(2027, 1, 1),
        contact: String? = "0911 234 567",
        tasks: List<HandoverTask> = listOf(HandoverTask("Flush", today.plusDays(10))),
        documents: Int = 1,
        spent: List<CurrencyTotal> = listOf(CurrencyTotal("USD", 15000)),
    ) = HandoverItem(
        name = name,
        roomName = "Kitchen",
        brand = "Vaillant",
        model = "ecoTEC",
        serialNumber = serial,
        purchaseDate = LocalDate.of(2025, 1, 1),
        warrantyEndDate = warranty,
        technicianContact = contact,
        tasks = tasks,
        documentCount = documents,
        spent = spent,
    )

    private fun data(vararg items: HandoverItem) = HandoverData(
        generatedOn = today,
        roomCount = 1,
        items = items.toList(),
    )

    private fun linesOf(sections: List<ReportSection>, title: String): List<String> =
        sections.first { section -> section.title == title }.lines

    @Test
    fun `everything on by default`() {
        val sections = HandoverComposer.compose(data(item()), HandoverOptions())

        assertEquals(
            listOf("Home", "Things", "Upkeep", "Documents", "Money"),
            sections.map { section -> section.title },
        )
    }

    @Test
    fun `unticking a section removes it entirely`() {
        val options = HandoverOptions(
            includeTasks = false,
            includeMoney = false,
            includeDocuments = false,
        )
        val titles = HandoverComposer.compose(data(item()), options).map { it.title }

        assertEquals(listOf("Home", "Things"), titles)
    }

    @Test
    fun `serials and contacts obey their own switches`() {
        val withoutSerials = HandoverComposer.compose(
            data(item()),
            HandoverOptions(includeSerials = false, includeContacts = false),
        )

        val things = linesOf(withoutSerials, "Things")
        assertFalse(things.any { line -> line.contains("SN-1") })
        assertFalse(things.any { line -> line.startsWith("  Contact") })
    }

    @Test
    fun `an absent serial prints no line at all`() {
        val things = linesOf(
            HandoverComposer.compose(data(item(serial = null)), HandoverOptions()),
            "Things",
        )

        assertFalse(things.any { line -> line.contains("Serial") })
    }

    @Test
    fun `warranty wording follows the generating date`() {
        val live = linesOf(HandoverComposer.compose(data(item()), HandoverOptions()), "Things")
        assertTrue(live.any { line -> line.contains("warranty until") })

        val expired = linesOf(
            HandoverComposer.compose(
                data(item(warranty = LocalDate.of(2024, 1, 1))),
                HandoverOptions(),
            ),
            "Things",
        )
        assertTrue(expired.any { line -> line.contains("warranty ran out") })
    }

    @Test
    fun `money is listed per currency and says so when there are several`() {
        val items = arrayOf(
            item(name = "Boiler", spent = listOf(CurrencyTotal("USD", 10000))),
            item(name = "Washer", spent = listOf(CurrencyTotal("ETB", 500000))),
        )

        val money = linesOf(HandoverComposer.compose(data(*items), HandoverOptions()), "Money")

        assertTrue(money.any { line -> line == "Total spent: USD 100.00" })
        assertTrue(money.any { line -> line == "Total spent: ETB 5000.00" })
        assertTrue(money.any { line -> line.contains("never added together") })
    }

    @Test
    fun `an empty household still produces a report that reads like one`() {
        val sections = HandoverComposer.compose(data(), HandoverOptions())

        assertTrue(linesOf(sections, "Things").single().startsWith("Nothing recorded"))
        assertTrue(linesOf(sections, "Upkeep").single().startsWith("No recurring upkeep"))
        assertTrue(linesOf(sections, "Documents").single().startsWith("No documents"))
        assertTrue(linesOf(sections, "Money").single().startsWith("No spending"))
    }

    @Test
    fun `tasks are listed under the thing they belong to`() {
        val upkeep = linesOf(
            HandoverComposer.compose(
                data(item(tasks = listOf(HandoverTask("Flush the system", today.plusDays(12)))),
                ),
                HandoverOptions(),
            ),
            "Upkeep",
        )

        assertTrue(upkeep.contains("Boiler"))
        assertTrue(upkeep.any { line -> line.contains("Flush the system") })
    }
}
