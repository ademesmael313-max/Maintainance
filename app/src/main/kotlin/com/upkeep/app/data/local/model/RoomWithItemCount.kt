package com.upkeep.app.data.local.model

import androidx.room.ColumnInfo
import com.upkeep.app.data.local.entity.RoomIcon

/** Projection for the Home screen: a room card and how many things live in it. */
data class RoomWithItemCount(
    val id: Long,
    val name: String,
    val icon: RoomIcon,
    @ColumnInfo(name = "sort_order")
    val order: Int,
    @ColumnInfo(name = "itemCount")
    val itemCount: Int,
)
