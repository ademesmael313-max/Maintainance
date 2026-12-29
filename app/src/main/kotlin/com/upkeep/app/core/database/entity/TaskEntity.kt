package com.upkeep.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.upkeep.app.core.model.IntervalUnit
import java.time.LocalDate

/**
 * A recurring piece of upkeep. [itemId] is optional so a task can stand alone
 * (for example "clear the gutters" that is not tied to one appliance).
 *
 * Deleting a task cascades to its service logs. See docs/DATA-LIFECYCLE.md.
 */
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["item_id"]),
        Index(value = ["next_due_date"]),
    ],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "item_id")
    val itemId: Long? = null,
    val title: String,
    @ColumnInfo(name = "interval_value")
    val intervalValue: Int = 3,
    @ColumnInfo(name = "interval_unit")
    val intervalUnit: IntervalUnit = IntervalUnit.MONTHS,
    @ColumnInfo(name = "next_due_date")
    val nextDueDate: LocalDate,
    /**
     * Pins a fixed calendar schedule: every occurrence is this date plus whole multiples of
     * the interval, so a series that starts on the 31st stays on the 31st. Null falls back to
     * [nextDueDate]. Ignored when [fixedSchedule] is false.
     */
    @ColumnInfo(name = "anchor_date")
    val anchorDate: LocalDate? = null,
    @ColumnInfo(name = "reminder_lead_days")
    val reminderLeadDays: Int = 3,
    @ColumnInfo(name = "estimated_cost_minor")
    val estimatedCostMinor: Long? = null,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String? = null,
    /** Free text: a filter size such as "XWF" or a part number. */
    @ColumnInfo(name = "part_size")
    val partSize: String? = null,
    /**
     * When false the next due date is calculated from the day the task was completed.
     * When true the task keeps a fixed calendar schedule (for example "1st of every month").
     */
    @ColumnInfo(name = "fixed_schedule")
    val fixedSchedule: Boolean = false,
)
