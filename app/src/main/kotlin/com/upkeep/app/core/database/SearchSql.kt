package com.upkeep.app.core.database

/**
 * Every statement that touches the FTS table, in one place.
 *
 * These are plain strings because Room is deliberately not told about `search_index`: the DAO
 * runs them through `@RawQuery`, which skips compile-time schema verification, so a hand-written
 * virtual table neither breaks the build nor gets its DDL owned by Room. The trade is that a
 * typo here is a runtime error, which is why they all live together and are covered by the
 * index-rebuild test path.
 */
object SearchSql {

    /**
     * Resolves an index row back to something tappable: the item's name, the task's title or the
     * document's store, the thing it belongs to, and a snippet with the matched words bracketed.
     */
    fun search(matchExpression: String): String = """
        SELECT search_index.kind AS kind,
               search_index.ref_id AS refId,
               CASE search_index.kind
                   WHEN '${SearchSchema.KIND_ITEM}'
                       THEN (SELECT items.name FROM items WHERE items.id = search_index.ref_id)
                   WHEN '${SearchSchema.KIND_TASK}'
                       THEN (SELECT tasks.title FROM tasks WHERE tasks.id = search_index.ref_id)
                   ELSE (SELECT documents.store_name FROM documents
                         WHERE documents.id = search_index.ref_id)
               END AS title,
               CASE search_index.kind
                   WHEN '${SearchSchema.KIND_TASK}'
                       THEN (SELECT items.name FROM tasks
                             JOIN items ON items.id = tasks.item_id
                             WHERE tasks.id = search_index.ref_id)
                   WHEN '${SearchSchema.KIND_DOCUMENT}'
                       THEN (SELECT items.name FROM documents
                             JOIN items ON items.id = documents.item_id
                             WHERE documents.id = search_index.ref_id)
                   ELSE NULL
               END AS context,
               snippet(search_index, 3, '[', ']', '…', 12) AS snippet
        FROM search_index
        WHERE search_index MATCH '$matchExpression'
        ORDER BY search_index.kind ASC, title COLLATE NOCASE ASC
        LIMIT 60
    """.trimIndent()

    fun deleteForItem(itemId: Long): String = """
        DELETE FROM ${SearchSchema.TABLE} WHERE docid IN (
            SELECT id * 10 + 1 FROM items WHERE id = $itemId
            UNION ALL
            SELECT id * 10 + 2 FROM tasks WHERE item_id = $itemId
            UNION ALL
            SELECT id * 10 + 3 FROM documents WHERE item_id = $itemId
        )
    """.trimIndent()

    fun deleteForTask(taskId: Long): String =
        "DELETE FROM ${SearchSchema.TABLE} WHERE docid = ${taskId * 10 + 2}"

    fun deleteForDocument(documentId: Long): String =
        "DELETE FROM ${SearchSchema.TABLE} WHERE docid = ${documentId * 10 + 3}"

    const val CLEAR = "DELETE FROM search_index"

    /** Rebuilds every row from the tables the user actually owns. Idempotent. */
    val backfill: List<String> = listOf(
        """
        INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
        SELECT id * 10 + 1, 'item', id, name,
               COALESCE(brand, '') || ' ' || COALESCE(model, '') || ' ' ||
               COALESCE(serial_number, '') || ' ' || COALESCE(store, '') || ' ' ||
               COALESCE(notes, '')
        FROM items
        """.trimIndent(),
        """
        INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
        SELECT tasks.id * 10 + 2, 'task', tasks.id, tasks.title,
               COALESCE((SELECT name FROM items WHERE items.id = tasks.item_id), '')
        FROM tasks
        """.trimIndent(),
        """
        INSERT OR REPLACE INTO search_index(docid, kind, ref_id, title, body)
        SELECT id * 10 + 3, 'document', id, COALESCE(store_name, ''),
               COALESCE(store_name, '') || ' ' || COALESCE(recognized_text, '')
        FROM documents
        """.trimIndent(),
    )
}
