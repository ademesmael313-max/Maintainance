package com.upkeep.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.DocumentType
import java.time.LocalDate

/**
 * A scanned receipt, warranty or manual. The file itself lives in app-private storage; only
 * the path is stored here, plus a thumbnail path so the vault grid never decodes a 12 MB photo
 * to draw a 120 dp square.
 *
 * Deleting an item deletes its documents, but SQLite cannot unlink files: the repository
 * deletes the file (and its thumbnail) after the row is gone. See docs/DATA-LIFECYCLE.md.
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
        Index(value = ["document_date"]),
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
    /** Stored so the viewer never has to sniff the bytes to know how to open them. */
    @ColumnInfo(name = "mime_type", defaultValue = "''")
    val mimeType: String = "image/jpeg",
    @ColumnInfo(name = "size_bytes", defaultValue = "0")
    val sizeBytes: Long = 0,
    /** PDF pages; 1 for a photograph. Used by the viewer's page control. */
    @ColumnInfo(name = "page_count", defaultValue = "1")
    val pageCount: Int = 1,
    @ColumnInfo(name = "source", defaultValue = "'FILE'")
    val source: DocumentSource = DocumentSource.FILE,
    /** Small JPEG next to the original, written off the main thread when the file is copied. */
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String? = null,
    @ColumnInfo(name = "store_name")
    val storeName: String? = null,
    @ColumnInfo(name = "document_date")
    val documentDate: LocalDate? = null,
    @ColumnInfo(name = "total_minor")
    val totalMinor: Long? = null,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String? = null,
    /** Text recognised on the document so any printed word can find it. */
    @ColumnInfo(name = "recognized_text")
    val recognizedText: String? = null,
    @ColumnInfo(name = "added_at")
    val addedAt: LocalDate = LocalDate.now(),
)
