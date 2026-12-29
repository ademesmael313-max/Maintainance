package com.upkeep.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Something the user owns. Money is stored in minor units plus the currency it was paid in,
 * dates are stored as [LocalDate] (epoch day via [com.upkeep.app.data.local.Converters]).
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
)

enum class ItemCategory {
    REFRIGERATOR,
    AIR_CONDITIONER,
    WATER_FILTER,
    SMOKE_ALARM,
    CAR,
    WASHING_MACHINE,
    DISHWASHER,
    WATER_HEATER,
    OVEN,
    HVAC,
    OTHER,
}
