package com.upkeep.app.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.upkeep.app.core.database.entity.ServiceLogEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** One completion, priced, with the thing it belongs to. The cost view's raw material. */
data class CostLogRow(
    @ColumnInfo(name = "item_id") val itemId: Long?,
    @ColumnInfo(name = "item_name") val itemName: String?,
    @ColumnInfo(name = "date_done") val dateDone: LocalDate,
    @ColumnInfo(name = "cost_minor") val costMinor: Long?,
    @ColumnInfo(name = "currency_code") val currencyCode: String?,
)

/** Just the money, for one thing. */
data class CostAmount(
    @ColumnInfo(name = "cost_minor") val costMinor: Long?,
    @ColumnInfo(name = "currency_code") val currencyCode: String?,
)

@Dao
interface ServiceLogDao {

    @Query("SELECT * FROM service_logs ORDER BY date_done DESC")
    fun observeAll(): Flow<List<ServiceLogEntity>>

    @Query("SELECT * FROM service_logs WHERE task_id = :taskId ORDER BY date_done DESC")
    fun observeForTask(taskId: Long): Flow<List<ServiceLogEntity>>

    @Query(
        """
        SELECT * FROM service_logs
        WHERE task_id IN (SELECT id FROM tasks WHERE item_id = :itemId)
        ORDER BY date_done DESC
        """,
    )
    fun observeForItem(itemId: Long): Flow<List<ServiceLogEntity>>

    /** Every completion photo path, so the orphan sweep never deletes a live file. */
    @Query("SELECT photo_path FROM service_logs WHERE photo_path IS NOT NULL")
    suspend fun getAllPhotoPaths(): List<String>

    /** Every completion, for a backup. */
    @Query("SELECT * FROM service_logs ORDER BY date_done")
    suspend fun getAll(): List<ServiceLogEntity>

    @Insert
    suspend fun insert(log: ServiceLogEntity): Long

    @Delete
    suspend fun delete(log: ServiceLogEntity)

    @Query("SELECT COALESCE(SUM(cost_minor), 0) FROM service_logs WHERE task_id = :taskId")
    suspend fun totalCostForTask(taskId: Long): Long

    @Query("DELETE FROM service_logs WHERE id = :logId")
    suspend fun deleteById(logId: Long)

    @Query(
        """
        SELECT COALESCE(SUM(cost_minor), 0) FROM service_logs
        WHERE task_id IN (SELECT id FROM tasks WHERE item_id = :itemId)
        """,
    )
    fun observeTotalCostForItem(itemId: Long): Flow<Long>
}
