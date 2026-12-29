package com.upkeep.app.core.data

import com.upkeep.app.core.database.SearchSchema
import com.upkeep.app.core.database.dao.SearchDao
import com.upkeep.app.core.database.dao.SearchHitRow
import com.upkeep.app.core.model.search.SearchHit
import com.upkeep.app.core.model.search.SearchKind
import com.upkeep.app.core.model.search.SearchQuery
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Global search. One FTS4 index covers items (name, brand, model, serial number, store, notes),
 * tasks (title) and documents (store name and every recognised word), so a word printed on a
 * scanned receipt and a serial number typed into an item are found by the same query.
 */
@Singleton
class SearchRepository @Inject constructor(
    private val searchDao: SearchDao,
) {

    /** Empty for a query too short to search: the UI says so rather than scanning everything. */
    suspend fun search(raw: String): List<SearchHit> {
        val match = SearchQuery.toMatchExpression(raw) ?: return emptyList()
        return searchDao.search(match).mapNotNull { row -> row.toHit() }
    }

    private fun SearchHitRow.toHit(): SearchHit? {
        val kind = when (this.kind) {
            SearchSchema.KIND_ITEM -> SearchKind.ITEM
            SearchSchema.KIND_TASK -> SearchKind.TASK
            SearchSchema.KIND_DOCUMENT -> SearchKind.DOCUMENT
            else -> null
        } ?: return null

        val resolvedTitle = title?.takeIf { value -> value.isNotBlank() }
            ?: context?.takeIf { value -> value.isNotBlank() }
            ?: return null

        return SearchHit(
            kind = kind,
            refId = refId,
            title = resolvedTitle,
            context = context?.takeIf { value -> value.isNotBlank() && value != resolvedTitle },
            snippet = snippet,
        )
    }
}
