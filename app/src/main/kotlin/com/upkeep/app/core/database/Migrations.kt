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

/**
 * Version 3 turns a document into something the app can actually show and search: its type, its
 * size, how many pages it has, where it came from, a thumbnail, the details read off it, and the
 * FTS4 index that makes any printed word findable.
 *
 * The new columns on `documents` are additive; the four that cannot be null carry the same
 * defaults the entity declares, so Room's schema check passes on an upgraded database. Rows that
 * existed before this version get `image/jpeg`, zero bytes and `FILE` — the honest answer for
 * "we never recorded it".
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE documents ADD COLUMN mime_type TEXT NOT NULL DEFAULT ''")
        database.execSQL("ALTER TABLE documents ADD COLUMN size_bytes INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE documents ADD COLUMN page_count INTEGER NOT NULL DEFAULT 1")
        database.execSQL("ALTER TABLE documents ADD COLUMN source TEXT NOT NULL DEFAULT 'FILE'")
        database.execSQL("ALTER TABLE documents ADD COLUMN thumbnail_path TEXT")
        database.execSQL("ALTER TABLE documents ADD COLUMN store_name TEXT")
        database.execSQL("ALTER TABLE documents ADD COLUMN document_date INTEGER")
        database.execSQL("ALTER TABLE documents ADD COLUMN total_minor INTEGER")
        database.execSQL("ALTER TABLE documents ADD COLUMN currency_code TEXT")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_documents_document_date ON documents(document_date)")

        // The search index: table, triggers and a backfill, so documents scanned before this
        // version are findable too.
        SearchSchema.install(database)
        SearchSchema.backfillStatements.forEach(database::execSQL)
    }
}

/**
 * Version 4 adds the one thing break mode needs that the app never asked for: who to call.
 *
 * Nullable and additive, so every existing item keeps working and simply shows no contact —
 * which is the honest state for "we never recorded it", not an error to fix.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE items ADD COLUMN technician_contact TEXT")
    }
}

/** Every migration, oldest first. Applied by [DatabaseModule]. */
val UpkeepMigrations: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
