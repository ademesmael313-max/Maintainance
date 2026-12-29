package com.upkeep.app.core.database

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The search index, written by hand rather than declared as a Room entity.
 *
 * Why hand-written: the index spans three tables (items, tasks, documents) and must stay in step
 * with cascading deletes. Room's `@Fts4(contentEntity = …)` binds an index to exactly one table,
 * and its schema validation would then own the table's exact DDL. A plain FTS4 table created by
 * SQL, kept up to date by triggers, leaves Room's schema checking to the entities it understands
 * and makes the index a rebuildable cache: `SearchDao.rebuild()` can regenerate every row from
 * the real tables at any time.
 *
 * `docid` is derived from the record (`id * 10 + kind`), so an update is an `INSERT OR REPLACE`
 * on a known rowid instead of a delete-then-insert.
 *
 * FTS4 rather than FTS5: FTS4 is present in every SQLite Android has shipped since API 21.
 */
object SearchSchema {

    const val TABLE = "search_index"

    const val KIND_ITEM = "item"
    const val KIND_TASK = "task"
    const val KIND_DOCUMENT = "document"

    private const val ITEM_OFFSET = 1L
    private const val TASK_OFFSET = 2L
    private const val DOCUMENT_OFFSET = 3L

    fun docId(kind: String, refId: Long): Long = refId * 10L + when (kind) {
        KIND_ITEM -> ITEM_OFFSET
        KIND_TASK -> TASK_OFFSET
        else -> DOCUMENT_OFFSET
    }

    private const val CREATE_TABLE = """
        CREATE VIRTUAL TABLE IF NOT EXISTS search_index USING FTS4(
            kind, ref_id, title, body, tokenize=unicode61
        )
    """

    private val ITEM_BODY = """
        COALESCE(new.brand, '') || ' ' || COALESCE(new.model, '') || ' ' ||
        COALESCE(new.serial_number, '') || ' ' || COALESCE(new.store, '') || ' ' ||
        COALESCE(new.notes, '')
    """

    private val TASK_BODY = """
        COALESCE((SELECT name FROM items WHERE items.id = new.item_id), '')
    """

    private val DOCUMENT_BODY = """
        COALESCE(new.store_name, '') || ' ' || COALESCE(new.recognized_text, '')
    """

    /**
     * Everything needed to make the index exist and stay current. Every statement is idempotent,
     * so it is safe to run on open, after a migration, and again after a rebuild.
     */
    val statements: List<String> = listOf(
        CREATE_TABLE,

        // Items: name, brand, model, serial number, store and notes.
        """
        CREATE TRIGGER IF NOT EXISTS search_items_insert AFTER INSERT ON items BEGIN
            INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
            VALUES (new.id * 10 + $ITEM_OFFSET, '$KIND_ITEM', new.id, new.name, $ITEM_BODY);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS search_items_update AFTER UPDATE ON items BEGIN
            INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
            VALUES (new.id * 10 + $ITEM_OFFSET, '$KIND_ITEM', new.id, new.name, $ITEM_BODY);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS search_items_delete AFTER DELETE ON items BEGIN
            DELETE FROM search_index WHERE docid = old.id * 10 + $ITEM_OFFSET;
        END
        """.trimIndent(),

        // Tasks: title, plus the name of the thing it belongs to.
        """
        CREATE TRIGGER IF NOT EXISTS search_tasks_insert AFTER INSERT ON tasks BEGIN
            INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
            VALUES (new.id * 10 + $TASK_OFFSET, '$KIND_TASK', new.id, new.title, $TASK_BODY);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS search_tasks_update AFTER UPDATE ON tasks BEGIN
            INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
            VALUES (new.id * 10 + $TASK_OFFSET, '$KIND_TASK', new.id, new.title, $TASK_BODY);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS search_tasks_delete AFTER DELETE ON tasks BEGIN
            DELETE FROM search_index WHERE docid = old.id * 10 + $TASK_OFFSET;
        END
        """.trimIndent(),

        // Documents: the store and every word recognised on the page.
        """
        CREATE TRIGGER IF NOT EXISTS search_documents_insert AFTER INSERT ON documents BEGIN
            INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
            VALUES (new.id * 10 + $DOCUMENT_OFFSET, '$KIND_DOCUMENT', new.id,
                    COALESCE(new.store_name, ''), $DOCUMENT_BODY);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS search_documents_update AFTER UPDATE ON documents BEGIN
            INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
            VALUES (new.id * 10 + $DOCUMENT_OFFSET, '$KIND_DOCUMENT', new.id,
                    COALESCE(new.store_name, ''), $DOCUMENT_BODY);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS search_documents_delete AFTER DELETE ON documents BEGIN
            DELETE FROM search_index WHERE docid = old.id * 10 + $DOCUMENT_OFFSET;
        END
        """.trimIndent(),
    )

    /** Fills an empty index from the real tables. Used by the migration and by recovery. */
    val backfillStatements: List<String> get() = SearchSql.backfill

    /** Adds the index to a database Room has just created. */
    fun install(db: SupportSQLiteDatabase) {
        statements.forEach(db::execSQL)
    }

    /**
     * Runs on every open: the statements are `IF NOT EXISTS`, so this repairs an index that a
     * previous version never created, and costs three DDL checks when everything is in place.
     */
    fun callback(): RoomDatabase.Callback = object : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            install(db)
        }
    }
}
