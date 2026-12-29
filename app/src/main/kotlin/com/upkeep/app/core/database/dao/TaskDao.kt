package com.upkeep.app.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.TaskCounts
import com.upkeep.app.core.model.timeline.TimelineTask
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY next_due_date")
    fun observeAll(): Flow<List<TaskEntity>>

    /** Tasks due on or before [endDate], earliest first. Used by the Timeline. */
    @Query("SELECT * FROM tasks WHERE next_due_date <= :endDate ORDER BY next_due_date")
    fun observeDueBy(endDate: LocalDate): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE item_id = :itemId ORDER BY next_due_date")
    fun observeForItem(itemId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE next_due_date <= :endDate ORDER BY next_due_date")
    suspend fun getDueBy(endDate: LocalDate): List<TaskEntity>

    @Query("UPDATE tasks SET next_due_date = :nextDueDate WHERE id = :taskId")
    suspend fun updateNextDueDate(taskId: Long, nextDueDate: LocalDate)

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE item_id = :itemId")
    suspend fun deleteForItem(itemId: Long)

    /** Every task, for a backup. */
    @Query("SELECT * FROM tasks ORDER BY next_due_date")
    suspend fun getAll(): List<TaskEntity>

    /** The soonest few tasks, for the home-screen widget. Includes overdue work by definition. */
    @Query("SELECT * FROM tasks ORDER BY next_due_date ASC, title COLLATE NOCASE ASC LIMIT :limit")
    suspend fun getNext(limit: Int): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM tasks WHERE next_due_date BETWEEN :from AND :to ORDER BY next_due_date")
    fun observeDueBetween(from: LocalDate, to: LocalDate): Flow<List<TaskEntity>>

    /**
     * Everything on the Timeline: due on or before [endDate], which includes overdue work,
     * with the owning item's name denormalised in for the row subtitle.
     */
    @Query(
        """
        SELECT tasks.id AS id,
               tasks.title AS title,
               tasks.item_id AS itemId,
               items.name AS itemName,
               tasks.next_due_date AS dueDate,
               tasks.interval_value AS intervalValue,
               tasks.interval_unit AS intervalUnit,
               tasks.estimated_cost_minor AS estimatedCostMinor,
               tasks.currency_code AS currencyCode,
               tasks.part_size AS partSize
        FROM tasks
        LEFT JOIN items ON items.id = tasks.item_id
        WHERE tasks.next_due_date <= :endDate
        ORDER BY tasks.next_due_date ASC, tasks.title COLLATE NOCASE ASC
        """,
    )
    fun observeTimeline(endDate: LocalDate): Flow<List<TimelineTask>>

    /** The same projection, read once, for the daily reminder worker. */
    @Query(
        """
        SELECT tasks.id AS id,
               tasks.title AS title,
               tasks.item_id AS itemId,
               items.name AS itemName,
               tasks.next_due_date AS dueDate,
               tasks.interval_value AS intervalValue,
               tasks.interval_unit AS intervalUnit,
               tasks.estimated_cost_minor AS estimatedCostMinor,
               tasks.currency_code AS currencyCode,
               tasks.part_size AS partSize
        FROM tasks
        LEFT JOIN items ON items.id = tasks.item_id
        WHERE tasks.next_due_date <= :endDate
        ORDER BY tasks.next_due_date ASC, tasks.title COLLATE NOCASE ASC
        """,
    )
    suspend fun getTimelineUntil(endDate: LocalDate): List<TimelineTask>

    /** Active tasks and how many of them are already late, for the health score. */
    @Query(
        """
        SELECT COUNT(*) AS total,
               COALESCE(SUM(CASE WHEN next_due_date < :today THEN 1 ELSE 0 END), 0) AS overdue
        FROM tasks
        """,
    )
    fun observeCounts(today: LocalDate): Flow<TaskCounts>
}
