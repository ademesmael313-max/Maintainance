package com.upkeep.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.upkeep.app.core.model.RoomIcon

/**
 * A room (or area) of the home. Named [RoomEntity] so it never collides with androidx.room.Room.
 *
 * Deleting a room never deletes items: `items.room_id` is `SET NULL`, so they simply become
 * unassigned. See docs/DATA-LIFECYCLE.md.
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
