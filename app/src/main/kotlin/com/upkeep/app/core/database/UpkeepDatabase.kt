package com.upkeep.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.upkeep.app.core.database.dao.DocumentDao
import com.upkeep.app.core.database.dao.ItemDao
import com.upkeep.app.core.database.dao.RoomDao
import com.upkeep.app.core.database.dao.ServiceLogDao
import com.upkeep.app.core.database.dao.TaskDao
import com.upkeep.app.core.database.entity.DocumentEntity
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity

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
