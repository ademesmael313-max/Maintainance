package com.upkeep.app.core.model

import androidx.room.ColumnInfo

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
