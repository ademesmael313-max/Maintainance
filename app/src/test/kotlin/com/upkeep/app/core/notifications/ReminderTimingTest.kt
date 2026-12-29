package com.upkeep.app.core.notifications

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderTimingTest {

    private val zone: ZoneId = ZoneId.of("Africa/Addis_Ababa") // UTC+3, no daylight saving

    private fun minutesUntil(now: LocalDateTime, hour: Int, minute: Int): Long =
        TimeUnit.MILLISECONDS.toMinutes(nextReminderDelayMillis(now, hour, minute, zone))

    @Test
    fun `before the reminder time the delay is the same day`() {
        val now = LocalDateTime.of(2026, 3, 12, 8, 0)
        assertEquals(60, minutesUntil(now, 9, 0))
    }

    @Test
    fun `after the reminder time the delay rolls to tomorrow`() {
        val now = LocalDateTime.of(2026, 3, 12, 10, 0)
        assertEquals(23 * 60, minutesUntil(now, 9, 0))
    }

    @Test
    fun `at the exact reminder time the next one is tomorrow`() {
        val now = LocalDateTime.of(2026, 3, 12, 9, 0)
        assertEquals(24 * 60, minutesUntil(now, 9, 0))
    }

    @Test
    fun `seconds and nanos are truncated, never rounded up`() {
        val now = LocalDateTime.of(2026, 3, 12, 8, 0, 45, 500_000_000)
        assertEquals(59, minutesUntil(now, 9, 0))
    }

    @Test
    fun `midnight is handled like any other time`() {
        val now = LocalDateTime.of(2026, 3, 12, 23, 30)
        assertEquals(30, minutesUntil(now, 0, 0))
    }

    @Test
    fun `crossing midnight rolls into the next day`() {
        val now = LocalDateTime.of(2026, 3, 31, 23, 45)
        assertEquals(15, minutesUntil(now, 0, 0))
    }

    @Test
    fun `a delay is never negative`() {
        val now = LocalDateTime.of(2026, 3, 12, 9, 0)
        assertTrue(nextReminderDelayMillis(now, 9, 0, zone) >= 0L)
    }

    @Test
    fun `out of range times are clamped instead of throwing`() {
        val now = LocalDateTime.of(2026, 3, 12, 8, 0)
        // 25:00 clamps to 23:00, which is 15 hours away.
        assertEquals(15 * 60, minutesUntil(now, 25, 0))
    }

    @Test
    fun `the minutes helper agrees with the millis helper`() {
        val now = LocalDateTime.of(2026, 3, 12, 7, 15)
        val expected = TimeUnit.MILLISECONDS.toMinutes(nextReminderDelayMillis(now, 9, 30))
        assertEquals(expected, nextReminderDelayMinutes(now, 9, 30))
    }
}
