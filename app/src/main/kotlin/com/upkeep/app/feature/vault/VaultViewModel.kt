package com.upkeep.app.feature.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.database.dao.DocumentWithItem
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.document.DocumentFacets
import com.upkeep.app.core.model.document.DocumentFilter
import com.upkeep.app.core.model.document.DocumentFilters
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** One card in the grid: the row, plus the facets the filters ask about. */
data class VaultDocument(
    val id: Long,
    val type: DocumentType,
    val mimeType: String,
    val thumbnailPath: String?,
    val storeName: String?,
    val itemId: Long,
    val itemName: String,
    val documentDate: LocalDate?,
    val addedAt: LocalDate,
    val totalMinor: Long?,
    val currencyCode: String?,
    val pageCount: Int,
    val facets: DocumentFacets,
)

data class VaultItemOption(val id: Long, val name: String)

data class VaultUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val documents: List<VaultDocument> = emptyList(),
    val totalCount: Int = 0,
    val items: List<VaultItemOption> = emptyList(),
    val years: List<Int> = emptyList(),
    val filter: DocumentFilter = DocumentFilter(),
) {
    val isEmpty: Boolean get() = !isLoading && totalCount == 0
    val isFiltered: Boolean get() = filter.isActive
    val isFilteredEmpty: Boolean get() = totalCount > 0 && documents.isEmpty()
}

@HiltViewModel
class VaultViewModel @Inject constructor(
    documentRepository: DocumentRepository,
    itemRepository: ItemRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(DocumentFilter())

    val uiState: StateFlow<VaultUiState> = combine(
        documentRepository.observeVault(),
        itemRepository.observeItems(),
        filter,
    ) { documents, items, activeFilter ->
        val cards = documents.map { row -> row.toCard() }
        VaultUiState(
            isLoading = false,
            documents = cards.filter { card -> DocumentFilters.matches(card.facets, activeFilter) },
            totalCount = cards.size,
            items = items.map { item -> VaultItemOption(item.id, item.name) },
            years = DocumentFilters.availableYears(cards.map { card -> card.facets.year }),
            filter = activeFilter,
        )
    }
        .catch { emit(VaultUiState(isLoading = false, hasError = true)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = VaultUiState(),
        )

    fun setTypeFilter(type: DocumentType?) {
        filter.value = filter.value.copy(type = type)
    }

    fun setItemFilter(itemId: Long?) {
        filter.value = filter.value.copy(itemId = itemId)
    }

    fun setYearFilter(year: Int?) {
        filter.value = filter.value.copy(year = year)
    }

    fun clearFilters() {
        filter.value = DocumentFilter()
    }

    private fun DocumentWithItem.toCard(): VaultDocument = VaultDocument(
        id = document.id,
        type = document.type,
        mimeType = document.mimeType,
        thumbnailPath = document.thumbnailPath,
        storeName = document.storeName,
        itemId = document.itemId,
        itemName = itemName,
        documentDate = document.documentDate,
        addedAt = document.addedAt,
        totalMinor = document.totalMinor,
        currencyCode = document.currencyCode,
        pageCount = document.pageCount,
        facets = DocumentFilters.facetsOf(
            type = document.type,
            itemId = document.itemId,
            documentDate = document.documentDate,
            addedAt = document.addedAt,
        ),
    )
}
