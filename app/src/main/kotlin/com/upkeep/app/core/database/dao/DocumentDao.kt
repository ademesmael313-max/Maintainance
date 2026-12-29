package com.upkeep.app.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.upkeep.app.core.database.entity.DocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Query("SELECT * FROM documents ORDER BY added_at DESC, id DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE item_id = :itemId ORDER BY added_at DESC, id DESC")
    fun observeForItem(itemId: Long): Flow<List<DocumentEntity>>

    /**
     * Free text search over recognised text. This is what makes a receipt findable by
     * any word printed on it.
     */
    @Query(
        """
        SELECT * FROM documents
        WHERE recognized_text LIKE '%' || :query || '%'
           OR file_path LIKE '%' || :query || '%'
        ORDER BY added_at DESC, id DESC
        """,
    )
    fun search(query: String): Flow<List<DocumentEntity>>

    @Insert
    suspend fun insert(document: DocumentEntity): Long

    @Update
    suspend fun update(document: DocumentEntity)

    @Delete
    suspend fun delete(document: DocumentEntity)

    @Query("SELECT COUNT(*) FROM documents")
    fun observeCount(): Flow<Int>

    @Query("SELECT file_path FROM documents WHERE item_id = :itemId")
    suspend fun getPathsForItem(itemId: Long): List<String>
}
