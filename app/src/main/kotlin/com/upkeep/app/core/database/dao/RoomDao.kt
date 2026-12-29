package com.upkeep.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.model.RoomWithItemCount
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {

    @Query("SELECT * FROM rooms ORDER BY sort_order, name COLLATE NOCASE")
    fun observeAll(): Flow<List<RoomEntity>>

    @Query(
        """
        SELECT r.id AS id,
               r.name AS name,
               r.icon AS icon,
               r.sort_order AS sort_order,
               COUNT(i.id) AS itemCount
        FROM rooms AS r
        LEFT JOIN items AS i ON i.room_id = r.id
        GROUP BY r.id, r.name, r.icon, r.sort_order
        ORDER BY r.sort_order, r.name COLLATE NOCASE
        """,
    )
    fun observeWithItemCounts(): Flow<List<RoomWithItemCount>>

    @Query("SELECT * FROM rooms WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): RoomEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(room: RoomEntity): Long

    @Update
    suspend fun update(room: RoomEntity)

    @Query("DELETE FROM rooms WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM rooms")
    suspend fun count(): Int

    @Query("SELECT * FROM rooms ORDER BY sort_order, name COLLATE NOCASE")
    suspend fun getAllOrdered(): List<RoomEntity>

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM rooms")
    suspend fun maxSortOrder(): Int

    @Query("SELECT COUNT(*) FROM rooms WHERE name = :name AND id != :excludingId")
    suspend fun countByName(name: String, excludingId: Long): Int

    @Update
    suspend fun updateAll(rooms: List<RoomEntity>)
}
