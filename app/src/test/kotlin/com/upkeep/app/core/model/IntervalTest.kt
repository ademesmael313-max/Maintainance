package com.upkeep.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IntervalTest {

    @Test
    fun `an interval keeps its value and unit`() {
        val interval = Interval(value = 3, unit = IntervalUnit.MONTHS)
        assertEquals(3, interval.value)
        assertEquals(IntervalUnit.MONTHS, interval.unit)
    }

    @Test
    fun `a zero or negative interval is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Interval(value = 0, unit = IntervalUnit.DAYS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Interval(value = -1, unit = IntervalUnit.WEEKS)
        }
    }
}
