package com.upkeep.app.core.model.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthScoreTest {

    @Test
    fun `no tasks means no percentage at all`() {
        val health = HealthScore(activeTasks = 0, overdueTasks = 0)

        assertFalse(health.hasTasks)
        assertNull(health.percent)
    }

    @Test
    fun `everything on time is one hundred percent`() {
        assertEquals(100, HealthScore(activeTasks = 4, overdueTasks = 0).percent)
    }

    @Test
    fun `one of four overdue is seventy five percent`() {
        assertEquals(75, HealthScore(activeTasks = 4, overdueTasks = 1).percent)
    }

    @Test
    fun `everything overdue is zero percent, not no percentage`() {
        val health = HealthScore(activeTasks = 3, overdueTasks = 3)
        assertEquals(0, health.percent)
        assertTrue(health.hasTasks)
    }

    @Test
    fun `an odd split rounds down so the score never flatters itself`() {
        assertEquals(66, HealthScore(activeTasks = 3, overdueTasks = 1).percent)
    }

    @Test
    fun `more overdue than active cannot go negative`() {
        val health = HealthScore(activeTasks = 1, overdueTasks = 5)
        assertEquals(0, health.onTimeTasks)
        assertEquals(0, health.percent)
    }
}
