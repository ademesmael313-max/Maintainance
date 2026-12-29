package com.upkeep.app.data.repository

import com.upkeep.app.data.local.dao.ItemDao
import com.upkeep.app.data.local.entity.ItemEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class ItemRepository @Inject constructor(
    private val itemDao: ItemDao,
) {

    fun observeItems(): Flow<List<ItemEntity>> = itemDao.observeAll()

    fun observeItemCount(): Flow<Int> = itemDao.observeCount()

    fun observeItem(id: Long): Flow<ItemEntity?> = itemDao.observeById(id)

    suspend fun addItem(item: ItemEntity): Long = itemDao.insert(item)

    suspend fun addItems(items: List<ItemEntity>) {
        if (items.isNotEmpty()) itemDao.insertAll(items)
    }

    suspend fun getItem(id: Long): ItemEntity? = itemDao.getById(id)
}
