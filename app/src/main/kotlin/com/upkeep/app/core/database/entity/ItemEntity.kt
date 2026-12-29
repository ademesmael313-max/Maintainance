package com.upkeep.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.upkeep.app.core.model.ItemCategory
import java.time.LocalDate

/**
 * Something the user owns. Money is stored in minor units plus the currency it was paid in,
 * dates are stored as [LocalDate] (epoch day via [com.upkeep.app.core.database.Converters]).
 *
 * Deleting an item cascades to its tasks, service logs and documents; the files those rows
 * point at are removed separately by the repository. See docs/DATA-LIFECYCLE.md.
 */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = RoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["room_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["room_id"]),
        Index(value = ["name"]),
    ],
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: ItemCategory = ItemCategory.OTHER,
    @ColumnInfo(name = "room_id")
    val roomId: Long? = null,
    val brand: String? = null,
    val model: String? = null,
    @ColumnInfo(name = "serial_number")
    val serialNumber: String? = null,
    @ColumnInfo(name = "purchase_date")
    val purchaseDate: LocalDate? = null,
    @ColumnInfo(name = "price_minor")
    val priceMinor: Long? = null,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String? = null,
    val store: String? = null,
    @ColumnInfo(name = "warranty_end_date")
    val warrantyEndDate: LocalDate? = null,
    @ColumnInfo(name = "photo_path")
    val photoPath: String? = null,
    val notes: String? = null,
    /**
     * Who to call when this thing breaks: a name, a number, an email, whatever the user would
     * otherwise have to look up at exactly the wrong moment. Free text on purpose — a phone
     * number is not the only answer.
     */
    @ColumnInfo(name = "technician_contact")
    val technicianContact: String? = null,
)
