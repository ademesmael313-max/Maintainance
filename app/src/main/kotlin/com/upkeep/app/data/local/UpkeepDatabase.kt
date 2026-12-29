package com.upkeep.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.upkeep.app.data.local.dao.DocumentDao
import com.upkeep.app.data.local.dao.ItemDao
import com.upkeep.app.data.local.dao.RoomDao
import com.upkeep.app.data.local.dao.ServiceLogDao
import com.upkeep.app.data.local.dao.TaskDao
import com.upkeep.app.data.local.entity.DocumentEntity
import com.upkeep.app.data.local.entity.ItemEntity
import com.upkeep.app.data.local.entity.RoomEntity
import com.upkeep.app.data.local.entity.ServiceLogEntity
import com.upkeep.app.data.local.entity.TaskEntity

/**
 * Version 1 of the offline database. Schemas are exported to app/schemas so every future
 * migration can be written and tested against a real snapshot.
 */
@Database(
    entities = [
        RoomEntity::class,
        ItemEntity::class,
        TaskEntity::class,
        ServiceLogEntity::class,
        DocumentEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class UpkeepDatabase : RoomDatabase() {

    abstract fun roomDao(): RoomDao

    abstract fun itemDao(): ItemDao

    abstract fun taskDao(): TaskDao

    abstract fun serviceLogDao(): ServiceLogDao

    abstract fun documentDao(): DocumentDao

    companion object {
        const val NAME = "upkeep.db"
    }
}
