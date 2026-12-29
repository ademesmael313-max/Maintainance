package com.upkeep.app.data.repository

import com.upkeep.app.data.local.dao.RoomDao
import com.upkeep.app.data.local.entity.RoomEntity
import com.upkeep.app.data.local.entity.RoomIcon
import com.upkeep.app.data.local.model.RoomWithItemCount
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class RoomRepository @Inject constructor(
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
        val inserted = roomDao.insert(RoomEntity(name = name, icon = icon, order = roomDao.count()))
        if (inserted > 0) return inserted
        return roomDao.findByName(name)?.id ?: error("Unable to create room $name")
    }
}
