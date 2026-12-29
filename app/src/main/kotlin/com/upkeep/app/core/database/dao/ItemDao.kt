package com.upkeep.app.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.model.ItemWithRoom
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    @Query("SELECT * FROM items ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE room_id = :roomId ORDER BY name COLLATE NOCASE")
    fun observeByRoom(roomId: Long): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<ItemEntity?>

    @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ItemEntity?

    @Query("SELECT COUNT(*) FROM items")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM items")
    suspend fun count(): Int

    @Query(
        """
        SELECT items.*, rooms.name AS room_name
        FROM items
        LEFT JOIN rooms ON rooms.id = items.room_id
        WHERE items.id = :id
        LIMIT 1
        """,
    )
    fun observeItemWithRoom(id: Long): Flow<ItemWithRoom?>

    @Query("SELECT * FROM items ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<ItemEntity>

    /** Items whose warranty ends on exactly [date]; used by the 60 and 14 day alerts. */
    @Query("SELECT * FROM items WHERE warranty_end_date = :date ORDER BY name COLLATE NOCASE")
    suspend fun getByWarrantyEnd(date: LocalDate): List<ItemEntity>

    @Insert
    suspend fun insert(item: ItemEntity): Long

    @Insert
    suspend fun insertAll(items: List<ItemEntity>): List<Long>

    @Update
    suspend fun update(item: ItemEntity)

    @Delete
    suspend fun delete(item: ItemEntity)
}
