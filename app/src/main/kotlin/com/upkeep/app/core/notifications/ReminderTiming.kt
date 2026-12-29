package com.upkeep.app.core.notifications

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * When the next daily reminder is due, as a WorkManager initial delay.
 *
 * Pure on purpose: "if the reminder time has already passed today, wait until tomorrow" is
 * exactly the kind of thing that breaks silently across midnight and daylight saving.
 */
fun nextReminderDelayMillis(
    now: LocalDateTime,
    hour: Int,
    minute: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): Long {
    val target = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    var next: LocalDateTime = now.withSecond(0).withNano(0)
        .withHour(target.hour)
        .withMinute(target.minute)
    if (!next.isAfter(now)) {
        next = next.plusDays(1)
    }
    val millis = ZonedDateTime.of(next, zone).toInstant().toEpochMilli() -
        ZonedDateTime.of(now, zone).toInstant().toEpochMilli()
    return millis.coerceAtLeast(0L)
}

/** The same delay in minutes, which is what [java.util.concurrent.TimeUnit] wants. */
fun nextReminderDelayMinutes(now: LocalDateTime, hour: Int, minute: Int): Long =
    TimeUnit.MILLISECONDS.toMinutes(nextReminderDelayMillis(now, hour, minute))
