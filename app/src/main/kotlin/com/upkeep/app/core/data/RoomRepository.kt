package com.upkeep.app.core.data

import androidx.room.withTransaction
import com.upkeep.app.core.database.UpkeepDatabase
import com.upkeep.app.core.database.dao.RoomDao
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.model.RoomIcon
import com.upkeep.app.core.model.RoomWithItemCount
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** What happened when a room was added or renamed, so the UI can say something specific. */
sealed interface RoomWriteResult {
    data class Saved(val roomId: Long) : RoomWriteResult
    data object BlankName : RoomWriteResult
    data object DuplicateName : RoomWriteResult
    data object Failed : RoomWriteResult
}

enum class ReorderDirection { EARLIER, LATER }

@Singleton
class RoomRepository @Inject constructor(
    private val database: UpkeepDatabase,
    private val roomDao: RoomDao,
) {

    fun observeRoomsWithItemCounts(): Flow<List<RoomWithItemCount>> = roomDao.observeWithItemCounts()

    fun observeRooms(): Flow<List<RoomEntity>> = roomDao.observeAll()

    /**
     * Rooms are created on demand: onboarding picks "Kitchen" once even if three appliances
     * land in it.
     */
    suspend fun getOrCreate(name: String, icon: RoomIcon): Long {
        roomDao.findByName(name)?.let { existing -> return existing.id }
        val inserted = roomDao.insert(
            RoomEntity(name = name, icon = icon, order = roomDao.maxSortOrder() + 1),
        )
        if (inserted > 0) return inserted
        return roomDao.findByName(name)?.id ?: error("Unable to create room $name")
    }

    suspend fun create(name: String): RoomWriteResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return RoomWriteResult.BlankName
        if (roomDao.countByName(trimmed, excludingId = 0L) > 0) return RoomWriteResult.DuplicateName
        return runCatching {
            val id = roomDao.insert(
                RoomEntity(name = trimmed, order = roomDao.maxSortOrder() + 1),
            )
            if (id > 0) RoomWriteResult.Saved(id) else RoomWriteResult.Failed
        }.getOrDefault(RoomWriteResult.Failed)
    }

    suspend fun rename(roomId: Long, name: String): RoomWriteResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return RoomWriteResult.BlankName
        val room = roomDao.findById(roomId) ?: return RoomWriteResult.Failed
        if (roomDao.countByName(trimmed, excludingId = roomId) > 0) {
            return RoomWriteResult.DuplicateName
        }
        return runCatching {
            roomDao.update(room.copy(name = trimmed))
            RoomWriteResult.Saved(roomId)
        }.getOrDefault(RoomWriteResult.Failed)
    }

    /** Items in the room are detached (`SET NULL`), never deleted. */
    suspend fun delete(roomId: Long) {
        database.withTransaction { roomDao.deleteById(roomId) }
    }

    /** Swaps a room with its neighbour and rewrites the whole order, in one transaction. */
    suspend fun move(roomId: Long, direction: ReorderDirection) {
        database.withTransaction {
            val rooms = roomDao.getAllOrdered().toMutableList()
            val from = rooms.indexOfFirst { room -> room.id == roomId }
            if (from < 0) return@withTransaction
            val to = if (direction == ReorderDirection.EARLIER) from - 1 else from + 1
            if (to !in rooms.indices) return@withTransaction
            rooms.add(to, rooms.removeAt(from))
            roomDao.updateAll(rooms.mapIndexed { position, room -> room.copy(order = position) })
        }
    }
}
