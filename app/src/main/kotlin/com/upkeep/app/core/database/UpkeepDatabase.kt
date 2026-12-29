package com.upkeep.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.upkeep.app.core.database.dao.DocumentDao
import com.upkeep.app.core.database.dao.ItemDao
import com.upkeep.app.core.database.dao.RoomDao
import com.upkeep.app.core.database.dao.SearchDao
import com.upkeep.app.core.database.dao.ServiceLogDao
import com.upkeep.app.core.database.dao.TaskDao
import com.upkeep.app.core.database.entity.DocumentEntity
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity

/**
 * The offline database. Schemas are exported to app/schemas so every future migration can be
 * written and tested against a real snapshot.
 *
 * Version 2 added `tasks.anchor_date` for fixed calendar schedules; version 3 added the
 * document columns and the FTS4 search index. See [UpkeepMigrations] and [SearchSchema].
 */
@Database(
    entities = [
        RoomEntity::class,
        ItemEntity::class,
        TaskEntity::class,
        ServiceLogEntity::class,
        DocumentEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class UpkeepDatabase : RoomDatabase() {

    abstract fun roomDao(): RoomDao

    abstract fun itemDao(): ItemDao

    abstract fun taskDao(): TaskDao

    abstract fun serviceLogDao(): ServiceLogDao

    abstract fun documentDao(): DocumentDao

    abstract fun searchDao(): SearchDao

    companion object {
        const val NAME = "upkeep.db"
    }
}
