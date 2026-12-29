package com.upkeep.app.core.model.receipt

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    private val today = LocalDate.of(2026, 3, 20)

    @Test
    fun `a German receipt gives a store, a date, a total and a currency`() {
        val text = """
            REWE Markt
            Hauptstrasse 12
            Datum 12.03.2026
            SUMME 12,50 EUR
        """.trimIndent()

        val suggestions = ReceiptParser.suggest(text, today)

        assertEquals("REWE Markt", suggestions.store)
        assertEquals(LocalDate.of(2026, 3, 12), suggestions.date)
        assertEquals(1250L, suggestions.totalMinor)
        assertEquals("EUR", suggestions.currencyCode)
    }

    @Test
    fun `an ISO date is read as it is written`() {
        val suggestions = ReceiptParser.suggest("Corner Shop\n2026-02-09\nTOTAL 4.00", today)
        assertEquals(LocalDate.of(2026, 2, 9), suggestions.date)
    }

    @Test
    fun `an ambiguous slash date is read day first and the user confirms it`() {
        // 03/04/2026 is either 3 April or 4 March; day-first is the wider convention.
        val suggestions = ReceiptParser.suggest("Shop\n03/04/2026\nTOTAL 9.99", today)
        assertEquals(LocalDate.of(2026, 4, 3), suggestions.date)
    }

    @Test
    fun `a number above twelve settles the order without guessing`() {
        val suggestions = ReceiptParser.suggest("Shop\n25/03/2026\nTOTAL 9.99", today)
        assertEquals(LocalDate.of(2026, 3, 25), suggestions.date)
    }

    @Test
    fun `month names are read in both orders`() {
        assertEquals(
            LocalDate.of(2026, 3, 12),
            ReceiptParser.suggest("Shop\n12 Mar 2026\nTOTAL 1.00", today).date,
        )
        assertEquals(
            LocalDate.of(2026, 3, 12),
            ReceiptParser.suggest("Shop\nMarch 12, 2026\nTOTAL 1.00", today).date,
        )
    }

    @Test
    fun `a date in the future is not a receipt date`() {
        val suggestions = ReceiptParser.suggest("Shop\n2027-01-01\nTOTAL 5.00", today)
        assertNull(suggestions.date)
    }

    @Test
    fun `an impossible calendar day is ignored rather than guessed at`() {
        val suggestions = ReceiptParser.suggest("Shop\n31/02/2026\nTOTAL 5.00", today)
        assertNull(suggestions.date)
    }

    @Test
    fun `the labelled total wins over a subtotal and over other numbers`() {
        val text = """
            Hardware Store
            SUBTOTAL 10.00
            VAT 1.00
            TOTAL 11.00
        """.trimIndent()

        assertEquals(1100L, ReceiptParser.suggest(text, today).totalMinor)
    }

    @Test
    fun `without a label the largest amount is the total`() {
        val text = """
            Cafe
            2.50
            4.00
            9.75
        """.trimIndent()

        assertEquals(975L, ReceiptParser.suggest(text, today).totalMinor)
    }

    @Test
    fun `phone numbers are not mistaken for money`() {
        val text = """
            Cafe
            Tel 0911 234 5678
            TOTAL 3.50
        """.trimIndent()

        assertEquals(350L, ReceiptParser.suggest(text, today).totalMinor)
    }

    @Test
    fun `amounts are parsed in both conventions`() {
        assertEquals(1250L, ReceiptParser.parseAmountToMinor("12.50"))
        assertEquals(1250L, ReceiptParser.parseAmountToMinor("12,50"))
        assertEquals(1250L, ReceiptParser.parseAmountToMinor("12.5"))
        assertEquals(123456L, ReceiptParser.parseAmountToMinor("1,234.56"))
        assertEquals(123456L, ReceiptParser.parseAmountToMinor("1.234,56"))
        assertEquals(123400L, ReceiptParser.parseAmountToMinor("1,234"))
        assertEquals(2500L, ReceiptParser.parseAmountToMinor("25"))
        assertNull(ReceiptParser.parseAmountToMinor("abc"))
        assertNull(ReceiptParser.parseAmountToMinor(""))
    }

    @Test
    fun `currency is read from a code or a symbol`() {
        assertEquals("USD", ReceiptParser.suggest("Shop\nTOTAL ${'$'}4.25", today).currencyCode)
        assertEquals("ETB", ReceiptParser.suggest("Shop\nTOTAL 250.00 ETB", today).currencyCode)
        assertNull(ReceiptParser.suggest("Shop\nTOTAL 4.25", today).currencyCode)
    }

    @Test
    fun `the store skips the phone line and the receipt number`() {
        val text = """
            TEL 0911 234567
            Receipt No. 4021
            Blue Nile Cafe
            TOTAL 6.00
        """.trimIndent()

        assertEquals("Blue Nile Cafe", ReceiptParser.suggest(text, today).store)
    }

    @Test
    fun `a line that is mostly digits is not a store name`() {
        val suggestions = ReceiptParser.suggest("123456789 12\nGreen Grocer\nTOTAL 2.00", today)
        assertEquals("Green Grocer", suggestions.store)
    }

    @Test
    fun `empty text suggests nothing at all`() {
        val suggestions = ReceiptParser.suggest("", today)
        assertTrue(suggestions.isEmpty)
        assertNull(suggestions.store)
        assertNull(suggestions.date)
        assertNull(suggestions.totalMinor)
    }

    @Test
    fun `text with no money and no date only suggests a store`() {
        val suggestions = ReceiptParser.suggest("Blue Nile Cafe\nThank you", today)
        assertEquals("Blue Nile Cafe", suggestions.store)
        assertNull(suggestions.totalMinor)
        assertNull(suggestions.date)
    }
}
