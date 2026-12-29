package com.upkeep.app.feature.task

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.common.formatMoneyForInput
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.navigation.TaskEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything on the task form. Only [title] is required. */
data class TaskForm(
    val title: String = "",
    val itemId: Long? = null,
    val intervalValue: String = "3",
    val intervalUnit: IntervalUnit = IntervalUnit.MONTHS,
    val nextDueDate: LocalDate = LocalDate.now().plusMonths(3),
    val fixedSchedule: Boolean = false,
    val leadDays: String = "3",
    val estimatedCost: String = "",
    val partSize: String = "",
)

data class TaskEditorUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val taskId: Long = 0L,
    val form: TaskForm = TaskForm(),
    val initialForm: TaskForm = TaskForm(),
    val items: List<ItemEntity> = emptyList(),
    val currencyCode: String = "USD",
    val showTitleError: Boolean = false,
    val intervalError: Boolean = false,
    val leadError: Boolean = false,
    val costError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val isSaved: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val isDeleted: Boolean = false,
) {
    val isDirty: Boolean get() = form != initialForm
}

@HiltViewModel
class TaskEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val taskRepository: TaskRepository,
    itemRepository: ItemRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val route: TaskEditorRoute = savedStateHandle.toRoute()

    private val _uiState = MutableStateFlow(TaskEditorUiState())
    val uiState: StateFlow<TaskEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val currency = settingsRepository.settings.first().currencyCode
            val items = itemRepository.getAllItems()
            val existing = if (route.taskId != 0L) taskRepository.getTask(route.taskId) else null

            val form = if (existing != null) {
                TaskForm(
                    title = existing.title,
                    itemId = existing.itemId,
                    intervalValue = existing.intervalValue.coerceAtLeast(1).toString(),
                    intervalUnit = existing.intervalUnit,
                    nextDueDate = existing.nextDueDate,
                    fixedSchedule = existing.fixedSchedule,
                    leadDays = existing.reminderLeadDays.coerceAtLeast(0).toString(),
                    estimatedCost = existing.estimatedCostMinor?.let { minor ->
                        formatMoneyForInput(minor, existing.currencyCode ?: currency)
                    }.orEmpty(),
                    partSize = existing.partSize.orEmpty(),
                )
            } else {
                val itemId = route.itemId.takeIf { id -> id != 0L }
                TaskForm(itemId = itemId)
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isNew = existing == null,
                    taskId = existing?.id ?: 0L,
                    form = form,
                    initialForm = form,
                    items = items,
                    currencyCode = currency,
                )
            }
        }
    }

    fun updateTitle(value: String) =
        updateForm({ it.copy(title = value) }, resetTitleError = true)

    fun updateIntervalValue(value: String) =
        updateForm({ it.copy(intervalValue = value) }, resetIntervalError = true)

    fun updateIntervalUnit(unit: IntervalUnit) = updateForm { it.copy(intervalUnit = unit) }

    fun updateNextDueDate(date: LocalDate) = updateForm { it.copy(nextDueDate = date) }

    fun updateFixedSchedule(fixed: Boolean) = updateForm { it.copy(fixedSchedule = fixed) }

    fun updateLeadDays(value: String) =
        updateForm({ it.copy(leadDays = value) }, resetLeadError = true)

    fun updateEstimatedCost(value: String) =
        updateForm({ it.copy(estimatedCost = value) }, resetCostError = true)

    fun updatePartSize(value: String) = updateForm { it.copy(partSize = value) }

    fun updateItem(itemId: Long?) = updateForm { it.copy(itemId = itemId) }

    private fun updateForm(
        transform: (TaskForm) -> TaskForm,
        resetTitleError: Boolean = false,
        resetIntervalError: Boolean = false,
        resetLeadError: Boolean = false,
        resetCostError: Boolean = false,
    ) {
        _uiState.update { state ->
            state.copy(
                form = transform(state.form),
                showTitleError = if (resetTitleError) false else state.showTitleError,
                intervalError = if (resetIntervalError) false else state.intervalError,
                leadError = if (resetLeadError) false else state.leadError,
                costError = if (resetCostError) false else state.costError,
            )
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val form = state.form
        val title = form.title.trim()

        if (title.isEmpty()) {
            _uiState.update { it.copy(showTitleError = true) }
            return
        }

        val interval = form.intervalValue.trim().toIntOrNull()
        if (interval == null || interval < 1 || interval > 999) {
            _uiState.update { it.copy(intervalError = true) }
            return
        }

        val leadDays = form.leadDays.trim().toIntOrNull()
        if (leadDays == null || leadDays < 0 || leadDays > 365) {
            _uiState.update { it.copy(leadError = true) }
            return
        }

        val costText = form.estimatedCost.trim()
        val costMinor = if (costText.isEmpty()) {
            null
        } else {
            parseMoneyToMinor(costText, state.currencyCode)
        }
        if (costText.isNotEmpty() && costMinor == null) {
            _uiState.update { it.copy(costError = true) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveFailed = false) }
            try {
                val entity = TaskEntity(
                    id = state.taskId,
                    itemId = form.itemId,
                    title = title,
                    intervalValue = interval,
                    intervalUnit = form.intervalUnit,
                    nextDueDate = form.nextDueDate,
                    // A fixed schedule is pinned to the due date the user picked.
                    anchorDate = if (form.fixedSchedule) form.nextDueDate else null,
                    reminderLeadDays = leadDays,
                    estimatedCostMinor = costMinor,
                    currencyCode = if (costMinor != null) state.currencyCode else null,
                    partSize = form.partSize.trim().ifBlank { null },
                    fixedSchedule = form.fixedSchedule,
                )
                val id = taskRepository.saveTask(entity)
                _uiState.update { current ->
                    current.copy(
                        isSaving = false,
                        isNew = false,
                        taskId = id,
                        initialForm = form,
                        isSaved = true,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    fun requestDelete() {
        if (_uiState.value.isNew) return
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun dismissDelete() = _uiState.update { it.copy(showDeleteDialog = false) }

    fun confirmDelete() {
        val state = _uiState.value
        if (state.taskId == 0L) return
        viewModelScope.launch {
            _uiState.update { it.copy(showDeleteDialog = false, isSaving = true) }
            try {
                taskRepository.getTask(state.taskId)?.let { task ->
                    taskRepository.deleteTask(task)
                }
                _uiState.update { it.copy(isSaving = false, isDeleted = true) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }
}
