package com.upkeep.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.upkeep.app.core.model.DocumentType
import java.time.LocalDate

/**
 * A scanned receipt, warranty or manual. The file itself lives in app-private storage;
 * only the path is stored here.
 *
 * Deleting an item deletes its documents, but SQLite cannot unlink files: the repository
 * deletes the file after the row is gone. See docs/DATA-LIFECYCLE.md.
 */
@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["item_id"]),
        Index(value = ["type"]),
    ],
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "item_id")
    val itemId: Long,
    val type: DocumentType = DocumentType.RECEIPT,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    /** Text recognised on the document so any printed word can find it. */
    @ColumnInfo(name = "recognized_text")
    val recognizedText: String? = null,
    @ColumnInfo(name = "added_at")
    val addedAt: LocalDate = LocalDate.now(),
)
