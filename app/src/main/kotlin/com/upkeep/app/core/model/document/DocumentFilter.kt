package com.upkeep.app.core.model.document

import com.upkeep.app.core.model.DocumentType
import java.time.LocalDate

/** What the vault is currently narrowed to. Every field is "no opinion" when null. */
data class DocumentFilter(
    val type: DocumentType? = null,
    val itemId: Long? = null,
    val year: Int? = null,
) {
    val isActive: Boolean get() = type != null || itemId != null || year != null
}

/** The facts a document is filtered by, extracted once so filtering stays pure and testable. */
data class DocumentFacets(
    val type: DocumentType,
    val itemId: Long,
    val year: Int,
)

/**
 * The vault's filter rules, pure Kotlin so "does a receipt from last year belonging to the
 * boiler show up when filtering by boiler and 2025" is a unit test rather than a guess.
 *
 * Year means the document's own date when it has one, otherwise the day it was added: a receipt
 * for a purchase in 2024 scanned today belongs to 2024, but a nameless photograph belongs to the
 * year it entered the app.
 */
object DocumentFilters {

    fun facetsOf(
        type: DocumentType,
        itemId: Long,
        documentDate: LocalDate?,
        addedAt: LocalDate,
    ): DocumentFacets = DocumentFacets(
        type = type,
        itemId = itemId,
        year = yearOf(documentDate, addedAt),
    )

    fun yearOf(documentDate: LocalDate?, addedAt: LocalDate): Int =
        documentDate?.year ?: addedAt.year

    fun matches(facets: DocumentFacets, filter: DocumentFilter): Boolean {
        if (filter.type != null && facets.type != filter.type) return false
        if (filter.itemId != null && facets.itemId != filter.itemId) return false
        if (filter.year != null && facets.year != filter.year) return false
        return true
    }

    /** Newest first, so the year menu reads like a timeline. */
    fun availableYears(years: Collection<Int>): List<Int> = years.distinct().sortedDescending()
}
