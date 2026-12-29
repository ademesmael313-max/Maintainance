package com.upkeep.app.core.database.dao

import androidx.room.Dao
import androidx.room.RawQuery
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.upkeep.app.core.database.SearchSchema
import com.upkeep.app.core.database.SearchSql

/** One row of the search index, resolved back to something a human can tap. */
data class SearchHitRow(
    val kind: String,
    val refId: Long,
    val title: String?,
    val context: String?,
    val snippet: String?,
)

/**
 * Reads and maintains the hand-written FTS4 table.
 *
 * `@RawQuery` on purpose: Room does not own `search_index`, so asking it to verify statements
 * against the schema would fail by design. The SQL all lives in [SearchSql].
 */
@Dao
interface SearchDao {

    @RawQuery
    suspend fun search(query: SupportSQLiteQuery): List<SearchHitRow>

    @RawQuery
    suspend fun execute(query: SupportSQLiteQuery)

    @RawQuery
    suspend fun scalar(query: SupportSQLiteQuery): Int

    suspend fun count(): Int =
        scalar(SimpleSQLiteQuery("SELECT COUNT(*) FROM ${SearchSchema.TABLE}"))

    suspend fun search(matchExpression: String): List<SearchHitRow> =
        search(SimpleSQLiteQuery(SearchSql.search(matchExpression)))

    /** Rebuilds every row from the tables. Called after a migration and by recovery. */
    suspend fun rebuild() {
        execute(SimpleSQLiteQuery(SearchSql.CLEAR))
        SearchSql.backfill.forEach { statement -> execute(SimpleSQLiteQuery(statement)) }
    }

    suspend fun deleteForItem(itemId: Long) = execute(SimpleSQLiteQuery(SearchSql.deleteForItem(itemId)))

    suspend fun deleteForTask(taskId: Long) = execute(SimpleSQLiteQuery(SearchSql.deleteForTask(taskId)))

    suspend fun deleteForDocument(documentId: Long) =
        execute(SimpleSQLiteQuery(SearchSql.deleteForDocument(documentId)))
}
