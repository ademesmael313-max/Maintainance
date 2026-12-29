package com.upkeep.app.core.model.timeline

import com.upkeep.app.core.model.IntervalUnit
import java.time.LocalDate

/**
 * One task as the Timeline needs it: enough to draw a row and to say what it belongs to,
 * with no entity and no Android in sight. Projected straight out of SQLite by `TaskDao`.
 */
data class TimelineTask(
    val id: Long,
    val title: String,
    val itemId: Long?,
    val itemName: String?,
    val dueDate: LocalDate,
    val intervalValue: Int,
    val intervalUnit: IntervalUnit,
    val estimatedCostMinor: Long? = null,
    val currencyCode: String? = null,
    /** Free text such as "XWF filter": what the job needs bought. */
    val partSize: String? = null,
)
