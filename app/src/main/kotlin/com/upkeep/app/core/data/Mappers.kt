package com.upkeep.app.core.data

import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.Interval
import com.upkeep.app.core.model.recurrence.RecurrenceSchedule

/**
 * The stored task, as the recurrence calculator sees it. A missing anchor falls back to the
 * current due date so rows written before the column existed still behave.
 */
fun TaskEntity.toSchedule(): RecurrenceSchedule = RecurrenceSchedule(
    interval = Interval(value = intervalValue.coerceAtLeast(1), unit = intervalUnit),
    fixed = fixedSchedule,
    anchorDate = anchorDate ?: nextDueDate,
)
