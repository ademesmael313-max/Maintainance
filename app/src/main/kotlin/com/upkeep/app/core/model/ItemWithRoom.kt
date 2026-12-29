package com.upkeep.app.core.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.upkeep.app.core.database.entity.ItemEntity

/** An item plus the name of the room it sits in, for the detail screen. */
data class ItemWithRoom(
    @Embedded val item: ItemEntity,
    @ColumnInfo(name = "room_name") val roomName: String?,
)
