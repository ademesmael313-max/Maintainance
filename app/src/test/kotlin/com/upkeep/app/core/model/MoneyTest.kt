package com.upkeep.app.core.model

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun `minor units format with the currency fraction digits`() {
        assertEquals("$12.34", formatMoney(amountMinor = 1234, currencyCode = "USD", locale = Locale.US))
        assertEquals("$0.05", formatMoney(amountMinor = 5, currencyCode = "USD", locale = Locale.US))
    }

    @Test
    fun `three decimal currencies keep their third digit`() {
        val formatted = formatMoney(amountMinor = 1234, currencyCode = "KWD", locale = Locale.US)
        assertTrue(formatted.contains("1.234"))
    }

    @Test
    fun `an unknown currency code falls back instead of throwing`() {
        assertEquals("XYZ 1234", formatMoney(amountMinor = 1234, currencyCode = "XYZ", locale = Locale.US))
    }

    @Test
    fun `money carries its own currency`() {
        assertEquals("$12.34", Money(1234, "USD").formatted(Locale.US))
    }
}
