package com.upkeep.app.core.data

import androidx.room.withTransaction
import com.upkeep.app.core.database.UpkeepDatabase
import com.upkeep.app.core.database.dao.DocumentDao
import com.upkeep.app.core.database.dao.DocumentWithItem
import com.upkeep.app.core.database.dao.ItemDao
import com.upkeep.app.core.database.dao.SearchDao
import com.upkeep.app.core.database.dao.ServiceLogDao
import com.upkeep.app.core.database.entity.DocumentEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * The vault: rows in `documents`, files in private storage, and the search index rows the
 * triggers maintain.
 *
 * Deletes follow the same two-phase rule as the rest of the app — collect the paths, delete the
 * row in a transaction, unlink afterwards — so a failed unlink can never resurrect a record the
 * user deleted. Thumbnails are deleted with their originals: they are copies, not records.
 */
@Singleton
class DocumentRepository @Inject constructor(
    private val database: UpkeepDatabase,
    private val documentDao: DocumentDao,
    private val itemDao: ItemDao,
    private val serviceLogDao: ServiceLogDao,
    private val searchDao: SearchDao,
    private val documentStore: DocumentStore,
    private val photoStore: PhotoStore,
) {

    fun observeVault(): Flow<List<DocumentWithItem>> = documentDao.observeVault()

    fun observeForItem(itemId: Long): Flow<List<DocumentWithItem>> =
        documentDao.observeForItem(itemId)

    fun observeDocument(documentId: Long): Flow<DocumentWithItem?> =
        documentDao.observeWithItem(documentId)

    fun observeCount(): Flow<Int> = documentDao.observeCount()

    suspend fun getDocument(documentId: Long): DocumentEntity? = documentDao.getById(documentId)

    /** Inserts a new document (id 0) or updates one. Returns the row id. */
    suspend fun saveDocument(document: DocumentEntity): Long =
        if (document.id == 0L) {
            documentDao.insert(document)
        } else {
            documentDao.update(document)
            document.id
        }

    /** Written when recognition finishes after the row already exists. */
    suspend fun saveRecognisedText(documentId: Long, text: String?) {
        database.withTransaction {
            documentDao.updateRecognizedText(documentId, text?.takeIf { it.isNotBlank() })
        }
    }

    suspend fun saveThumbnail(documentId: Long, path: String?) {
        database.withTransaction { documentDao.updateThumbnail(documentId, path) }
    }

    /** Deletes the row, its index row and both files. */
    suspend fun deleteDocument(documentId: Long) {
        val document = documentDao.getById(documentId) ?: return
        database.withTransaction {
            documentDao.deleteById(documentId)
            searchDao.deleteForDocument(documentId)
        }
        documentStore.delete(document.thumbnailPath)
        documentStore.delete(document.filePath)
    }

    /**
     * Housekeeping, run once when the app starts:
     * 1. rebuild the search index if it is empty while records exist (an index that predates the
     *    triggers, or one a future bug clears);
     * 2. delete files in private storage that no row refers to.
     */
    suspend fun runMaintenance() {
        val hasRecords = itemDao.getAll().isNotEmpty()
        if (hasRecords && searchDao.count() == 0) {
            database.withTransaction { searchDao.rebuild() }
        }

        val referenced = buildSet {
            addAll(documentDao.getAllFilePaths())
            addAll(documentDao.getAllThumbnailPaths())
            itemDao.getAll().mapNotNullTo(this) { item -> item.photoPath }
            serviceLogDao.getAllPhotoPaths().let { addAll(it) }
        }
        documentStore.sweepOrphans(referenced)
        photoStore.sweepOrphans(referenced)
    }

    /** Rebuilds the whole index. Exposed so a future repair screen can call it. */
    suspend fun rebuildSearchIndex() {
        database.withTransaction { searchDao.rebuild() }
    }
}
