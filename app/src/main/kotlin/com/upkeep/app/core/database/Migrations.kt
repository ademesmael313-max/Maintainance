package com.upkeep.app.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 2 adds the anchor that a fixed calendar schedule is pinned to. The column is
 * additive and nullable, so existing rows keep working: a null anchor falls back to the
 * task's current due date when the recurrence is calculated.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE tasks ADD COLUMN anchor_date INTEGER")
    }
}

/** Every migration, oldest first. Applied by [DatabaseModule]. */
val UpkeepMigrations: Array<Migration> = arrayOf(MIGRATION_1_2)
