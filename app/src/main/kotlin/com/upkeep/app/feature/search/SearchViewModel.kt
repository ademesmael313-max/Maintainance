package com.upkeep.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.SearchRepository
import com.upkeep.app.core.model.search.SearchHit
import com.upkeep.app.core.model.search.SearchQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<SearchHit> = emptyList(),
    val hasSearched: Boolean = false,
    val tooShort: Boolean = false,
    val hasError: Boolean = false,
) {
    /** A search ran and matched nothing — different from not having searched yet. */
    val isEmpty: Boolean get() = hasSearched && !isSearching && results.isEmpty()

    val isEmpty: Boolean get() = hasSearched && !isSearching && results.isEmpty() && !hasError
}

/**
 * Search runs as the user types, against the FTS index rather than the tables: prefix matching,
 * a ranked-by-nothing-but-alphabetical result list, and no scanning of every note on the device
 * per keystroke.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<SearchUiState> = query
        .debounce { value -> if (value.isBlank()) 0L else TYPING_PAUSE_MILLIS }
        .flatMapLatest { raw ->
            val trimmed = raw.trim()
            when {
                trimmed.isEmpty() -> flowOf(SearchUiState(query = raw))

                !SearchQuery.canSearch(trimmed) -> flowOf(
                    SearchUiState(query = raw, tooShort = true, hasSearched = false),
                )

                else -> flow {
                    emit(SearchUiState(query = raw, isSearching = true))
                    val hits = runCatching { searchRepository.search(trimmed) }.getOrNull()
                    emit(
                        SearchUiState(
                            query = raw,
                            isSearching = false,
                            results = hits.orEmpty(),
                            hasSearched = true,
                            hasError = hits == null,
                        ),
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = SearchUiState(),
        )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clear() {
        query.value = ""
    }

    private companion object {
        /** Long enough to skip the middle of a word, short enough to feel live. */
        const val TYPING_PAUSE_MILLIS = 220L
    }
}
