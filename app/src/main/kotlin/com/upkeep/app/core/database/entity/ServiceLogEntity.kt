package com.upkeep.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * One completion of a [TaskEntity]. Written every time a task is marked done, and the
 * source of truth for service history and the cost view.
 */
@Entity(
    tableName = "service_logs",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["task_id"]),
        Index(value = ["date_done"]),
    ],
)
data class ServiceLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "task_id")
    val taskId: Long,
    @ColumnInfo(name = "date_done")
    val dateDone: LocalDate,
    @ColumnInfo(name = "cost_minor")
    val costMinor: Long? = null,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String? = null,
    @ColumnInfo(name = "performed_by")
    val performedBy: String? = null,
    val note: String? = null,
    @ColumnInfo(name = "photo_path")
    val photoPath: String? = null,
)
