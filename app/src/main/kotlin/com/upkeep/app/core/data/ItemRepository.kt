package com.upkeep.app.core.data

import androidx.room.withTransaction
import com.upkeep.app.core.database.UpkeepDatabase
import com.upkeep.app.core.database.dao.DocumentDao
import com.upkeep.app.core.database.dao.ItemDao
import com.upkeep.app.core.database.dao.SearchDao
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.model.ItemWithRoom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class ItemRepository @Inject constructor(
    private val database: UpkeepDatabase,
    private val itemDao: ItemDao,
    private val documentDao: DocumentDao,
    private val searchDao: SearchDao,
    private val photoStore: PhotoStore,
    private val documentStore: DocumentStore,
) {

    fun observeItems(): Flow<List<ItemEntity>> = itemDao.observeAll()

    fun observeItemCount(): Flow<Int> = itemDao.observeCount()

    /** Read once, for the free-limit check at the moment a new thing is saved. */
    suspend fun getItemCount(): Int = itemDao.count()

    fun observeItem(id: Long): Flow<ItemEntity?> = itemDao.observeById(id)

    fun observeItemWithRoom(id: Long): Flow<ItemWithRoom?> = itemDao.observeItemWithRoom(id)

    suspend fun getItem(id: Long): ItemEntity? = itemDao.getById(id)

    suspend fun getAllItems(): List<ItemEntity> = itemDao.getAll()

    /** Items whose warranty ends on exactly [date]; the reminder worker's alert candidate list. */
    suspend fun getByWarrantyEnd(date: java.time.LocalDate): List<ItemEntity> =
        itemDao.getByWarrantyEnd(date)

    /** Inserts a new item (id 0) or updates an existing one. Returns the row id. */
    suspend fun saveItem(item: ItemEntity): Long =
        if (item.id == 0L) itemDao.insert(item) else {
            itemDao.update(item)
            item.id
        }

    suspend fun addItem(item: ItemEntity): Long = itemDao.insert(item)

    suspend fun addItems(items: List<ItemEntity>) {
        if (items.isNotEmpty()) itemDao.insertAll(items)
    }

    /**
     * Deletes the row (which cascades to tasks, logs and documents) and then unlinks the
     * files those rows pointed at. The unlink happens after the commit on purpose: a failed
     * file delete must not resurrect data the user asked to remove.
     */
    suspend fun deleteItem(itemId: Long) {
        val item = itemDao.getById(itemId) ?: return
        val documentFiles = documentDao.getFilesForItem(itemId)
        database.withTransaction {
            // Before the delete: the statement finds the item's tasks and documents by asking
            // the tables, and a cascade has already removed them by the time it would run
            // after. The triggers also cover these rows; doing it here means the index cannot
            // depend on whether this SQLite build fires triggers for cascaded deletes.
            searchDao.deleteForItem(itemId)
            itemDao.delete(item)
        }
        documentFiles.forEach { files ->
            documentStore.delete(files.filePath)
            documentStore.delete(files.thumbnailPath)
        }
        photoStore.delete(item.photoPath)
    }
}
