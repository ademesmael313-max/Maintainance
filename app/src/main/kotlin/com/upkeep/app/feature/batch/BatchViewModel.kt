package com.upkeep.app.feature.batch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.model.batch.BatchPlan
import com.upkeep.app.core.model.batch.BatchPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class BatchUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val plan: BatchPlan = BatchPlan(
        groups = emptyList(),
        parts = emptyList(),
        costs = emptyList(),
        taskCount = 0,
    ),
)

/**
 * The weekend plan, read once per visit.
 *
 * The window is a week of *dates*, not a week of reminders: it comes from the same timeline
 * projection the Timeline screen uses, so a job can never be due there and absent here.
 */
@HiltViewModel
class BatchViewModel @Inject constructor(
    taskRepository: TaskRepository,
) : ViewModel() {

    private val today = LocalDate.now()

    val uiState: StateFlow<BatchUiState> = taskRepository
        .observeTimeline(today.plusDays(BatchPlanner.DEFAULT_WINDOW_DAYS.toLong()))
        .map { tasks ->
            BatchUiState(
                isLoading = false,
                today = today,
                plan = BatchPlanner.plan(tasks = tasks, today = today),
            )
        }
        .catch { emit(BatchUiState(isLoading = false, hasError = true, today = today)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = BatchUiState(today = today),
        )
}
