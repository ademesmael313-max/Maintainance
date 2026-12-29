package com.upkeep.app.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.upkeep.app.core.database.entity.DocumentEntity
import kotlinx.coroutines.flow.Flow

/** A document with the name of the thing it belongs to, for the vault grid. */
data class DocumentWithItem(
    @Embedded val document: DocumentEntity,
    @ColumnInfo(name = "item_name") val itemName: String,
)

/** The two files a document owns: the original and its thumbnail. */
data class DocumentFiles(
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String?,
)

@Dao
interface DocumentDao {

    @Query(
        """
        SELECT documents.*, items.name AS item_name
        FROM documents
        JOIN items ON items.id = documents.item_id
        ORDER BY documents.added_at DESC, documents.id DESC
        """,
    )
    fun observeVault(): Flow<List<DocumentWithItem>>

    @Query(
        """
        SELECT documents.*, items.name AS item_name
        FROM documents
        JOIN items ON items.id = documents.item_id
        WHERE documents.id = :documentId
        """,
    )
    fun observeWithItem(documentId: Long): Flow<DocumentWithItem?>

    @Query(
        """
        SELECT documents.*, items.name AS item_name
        FROM documents
        JOIN items ON items.id = documents.item_id
        WHERE documents.item_id = :itemId
        ORDER BY documents.added_at DESC, documents.id DESC
        """,
    )
    fun observeForItem(itemId: Long): Flow<List<DocumentWithItem>>

    @Query("SELECT * FROM documents WHERE id = :documentId")
    suspend fun getById(documentId: Long): DocumentEntity?

    @Insert
    suspend fun insert(document: DocumentEntity): Long

    @Update
    suspend fun update(document: DocumentEntity)

    @Delete
    suspend fun delete(document: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :documentId")
    suspend fun deleteById(documentId: Long)

    /** Written once recognition finishes, without touching the rest of the row. */
    @Query("UPDATE documents SET recognized_text = :text WHERE id = :documentId")
    suspend fun updateRecognizedText(documentId: Long, text: String?)

    @Query("UPDATE documents SET thumbnail_path = :path WHERE id = :documentId")
    suspend fun updateThumbnail(documentId: Long, path: String?)

    @Query("SELECT file_path AS file_path, thumbnail_path AS thumbnail_path FROM documents WHERE item_id = :itemId")
    suspend fun getFilesForItem(itemId: Long): List<DocumentFiles>

    @Query("SELECT file_path FROM documents")
    suspend fun getAllFilePaths(): List<String>

    /** Every document, for a backup. */
    @Query("SELECT * FROM documents ORDER BY added_at")
    suspend fun getAll(): List<DocumentEntity>

    @Query("SELECT thumbnail_path FROM documents WHERE thumbnail_path IS NOT NULL")
    suspend fun getAllThumbnailPaths(): List<String>

    @Query("SELECT COUNT(*) FROM documents")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun count(): Int
}
