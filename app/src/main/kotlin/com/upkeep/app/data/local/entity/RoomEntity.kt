package com.upkeep.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A room (or area) of the home. Named [RoomEntity] so it never collides with androidx.room.Room.
 */
@Entity(
    tableName = "rooms",
    indices = [Index(value = ["name"], unique = true)],
)
data class RoomEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val icon: RoomIcon = RoomIcon.OTHER,
    @ColumnInfo(name = "sort_order")
    val order: Int = 0,
)

enum class RoomIcon {
    KITCHEN,
    LIVING_ROOM,
    BEDROOM,
    BATHROOM,
    LAUNDRY,
    GARAGE,
    HALLWAY,
    OUTDOOR,
    OTHER,
}
