package com.upkeep.app.feature.costs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.model.cost.CostLedger
import com.upkeep.app.core.model.cost.ItemCost
import com.upkeep.app.core.model.cost.YearCost
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CostUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val years: List<YearCost> = emptyList(),
    val items: List<ItemCost> = emptyList(),
    /** Completions with no cost or no currency: counted, never added. */
    val unpriced: Int = 0,
) {
    val isEmpty: Boolean get() = !isLoading && years.isEmpty()
}

/**
 * What upkeep has cost, by year and by thing.
 *
 * The adding up happens in [CostLedger], which keeps one total per currency and never merges
 * them; this only shapes the result for the screen. The same ledger feeds the total on the item
 * screen, so the two cannot disagree.
 */
@HiltViewModel
class CostViewModel @Inject constructor(
    taskRepository: TaskRepository,
) : ViewModel() {

    val uiState: StateFlow<CostUiState> = taskRepository.observeCostLedger()
        .map { lines ->
            CostUiState(
                isLoading = false,
                years = CostLedger.byYear(lines),
                items = CostLedger.byItem(lines),
                unpriced = CostLedger.unpricedCount(lines),
            )
        }
        .catch { emit(CostUiState(isLoading = false, hasError = true)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = CostUiState(),
        )
}
