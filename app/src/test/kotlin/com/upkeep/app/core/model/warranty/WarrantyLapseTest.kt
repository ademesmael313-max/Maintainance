package com.upkeep.app.core.model.warranty

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WarrantyLapseTest {

    private val purchased = LocalDate.of(2025, 1, 1)
    private val ends = LocalDate.of(2027, 1, 1)

    @Test
    fun `no end date means no ring at all`() {
        assertNull(WarrantyLapse.remainingFraction(purchased, null, LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun `halfway through is about half`() {
        val fraction = WarrantyLapse.remainingFraction(purchased, ends, LocalDate.of(2026, 1, 1))
        assertEquals(0.5f, fraction!!, 0.01f)
    }

    @Test
    fun `the first day is full and the last day is nearly empty`() {
        assertEquals(1f, WarrantyLapse.remainingFraction(purchased, ends, purchased)!!, 0.001f)

        val lastDay = WarrantyLapse.remainingFraction(purchased, ends, LocalDate.of(2026, 12, 31))!!
        assertEquals(0f, lastDay, 0.01f)
    }

    @Test
    fun `a warranty that has run out is empty, not negative`() {
        assertEquals(
            0f,
            WarrantyLapse.remainingFraction(purchased, ends, LocalDate.of(2027, 3, 1))!!,
            0f,
        )
    }

    @Test
    fun `without a purchase date it is all or nothing`() {
        assertEquals(1f, WarrantyLapse.remainingFraction(null, ends, LocalDate.of(2026, 1, 1))!!, 0f)
        assertEquals(0f, WarrantyLapse.remainingFraction(null, ends, LocalDate.of(2027, 6, 1))!!, 0f)
    }

    @Test
    fun `a warranty that ends the day it starts never shows a fraction of a day`() {
        assertEquals(
            1f,
            WarrantyLapse.remainingFraction(purchased, purchased, purchased)!!,
            0f,
        )
        assertEquals(
            0f,
            WarrantyLapse.remainingFraction(purchased, purchased, purchased.plusDays(1))!!,
            0f,
        )
    }
}
