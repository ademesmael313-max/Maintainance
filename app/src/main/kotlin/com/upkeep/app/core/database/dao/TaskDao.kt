package com.upkeep.app.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.upkeep.app.core.database.entity.TaskEntity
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

    @Query("SELECT COUNT(*) FROM tasks")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM tasks WHERE next_due_date BETWEEN :from AND :to ORDER BY next_due_date")
    fun observeDueBetween(from: LocalDate, to: LocalDate): Flow<List<TaskEntity>>
}
