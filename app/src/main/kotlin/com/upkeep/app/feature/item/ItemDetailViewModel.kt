package com.upkeep.app.feature.item

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.PhotoStore
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TaskCompletion
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.database.dao.DocumentWithItem
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.cost.CurrencyTotal
import com.upkeep.app.feature.completion.CompletionDraft
import com.upkeep.app.navigation.ItemDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ItemDetailContent(
    val item: ItemEntity,
    val roomName: String?,
    val tasks: List<TaskEntity>,
    val logs: List<ServiceLogEntity>,
    val documents: List<DocumentWithItem>,
    val spent: List<CurrencyTotal>,
    val currencyCode: String,
)

sealed interface ItemDetailUiState {
    data object Loading : ItemDetailUiState
    data object NotFound : ItemDetailUiState
    data object Error : ItemDetailUiState
    data class Content(val content: ItemDetailContent) : ItemDetailUiState
}

/** One-off things that are spoken through a snackbar rather than kept in state. */
sealed interface ItemDetailEvent {
    data class Completed(val completion: TaskCompletion) : ItemDetailEvent
    data object CompletionFailed : ItemDetailEvent
    data object Undone : ItemDetailEvent
    data object DeleteFailed : ItemDetailEvent
    data object Deleted : ItemDetailEvent
}

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val taskRepository: TaskRepository,
    private val documentRepository: DocumentRepository,
    private val photoStore: PhotoStore,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val route: ItemDetailRoute = savedStateHandle.toRoute()

    private val _events = MutableSharedFlow<ItemDetailEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ItemDetailEvent> = _events.asSharedFlow()

    /** The task whose "mark done" sheet is open, if any. */
    private val _completionTarget = MutableStateFlow<TaskEntity?>(null)
    val completionTarget: StateFlow<TaskEntity?> = _completionTarget.asStateFlow()

    private val _showDeleteDialog = MutableStateFlow(false)
    val showDeleteDialog: StateFlow<Boolean> = _showDeleteDialog.asStateFlow()

    /** The four flows that change on every edit; combined first so the total can join them. */
    private data class LiveRows(
        val itemWithRoom: com.upkeep.app.core.model.ItemWithRoom?,
        val tasks: List<TaskEntity>,
        val logs: List<ServiceLogEntity>,
        val documents: List<DocumentWithItem>,
    )

    val uiState: StateFlow<ItemDetailUiState> = combine(
        combine(
            itemRepository.observeItemWithRoom(route.itemId),
            taskRepository.observeTasksForItem(route.itemId),
            taskRepository.observeLogsForItem(route.itemId),
            documentRepository.observeForItem(route.itemId),
        ) { itemWithRoom, tasks, logs, documents ->
            LiveRows(itemWithRoom, tasks, logs, documents)
        },
        taskRepository.observeTotalSpent(route.itemId),
        settingsRepository.settings,
    ) { rows, totalSpent, settings ->
        val itemWithRoom = rows.itemWithRoom
        if (itemWithRoom == null) {
            ItemDetailUiState.NotFound
        } else {
            ItemDetailUiState.Content(
                ItemDetailContent(
                    item = itemWithRoom.item,
                    roomName = itemWithRoom.roomName,
                    tasks = rows.tasks,
                    logs = rows.logs,
                    documents = rows.documents,
                    spent = totalSpent,
                    currencyCode = itemWithRoom.item.currencyCode ?: settings.currencyCode,
                ),
            )
        }
    }
        .catch { emit(ItemDetailUiState.Error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ItemDetailUiState.Loading,
        )

    fun requestComplete(task: TaskEntity) {
        _completionTarget.value = task
    }

    fun dismissComplete() {
        _completionTarget.value = null
    }

    /**
     * Writes the ServiceLog — date, cost, who, note and photo, all optional — and rolls the due
     * date in one transaction, then tells the screen so it can offer Undo while the snackbar is up.
     */
    fun confirmComplete(draft: CompletionDraft) {
        val task = _completionTarget.value ?: return
        _completionTarget.value = null
        val currency = (uiState.value as? ItemDetailUiState.Content)?.content?.currencyCode
            ?: "USD"
        val trimmedCost = draft.costText.trim()
        val costMinor = if (trimmedCost.isEmpty()) {
            null
        } else {
            parseMoneyToMinor(trimmedCost, currency)
        }

        viewModelScope.launch {
            try {
                val photoPath = draft.photoUri?.let { uri -> photoStore.saveFrom(uri) }
                val completion = taskRepository.completeTask(
                    taskId = task.id,
                    completedOn = draft.doneOn,
                    costMinor = costMinor,
                    performedBy = draft.performedBy.trim().ifBlank { null },
                    note = draft.note.trim().ifBlank { null },
                    photoPath = photoPath,
                )
                if (completion != null) {
                    _events.emit(ItemDetailEvent.Completed(completion))
                } else {
                    _events.emit(ItemDetailEvent.CompletionFailed)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.emit(ItemDetailEvent.CompletionFailed)
            }
        }
    }

    fun undo(completion: TaskCompletion) {
        viewModelScope.launch {
            try {
                taskRepository.undoCompletion(completion)
                _events.emit(ItemDetailEvent.Undone)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                // Undo is best effort: the snackbar is gone, but the data is untouched.
            }
        }
    }

    fun requestDelete() {
        _showDeleteDialog.value = true
    }

    fun dismissDelete() {
        _showDeleteDialog.value = false
    }

    fun confirmDelete() {
        _showDeleteDialog.value = false
        viewModelScope.launch {
            try {
                itemRepository.deleteItem(route.itemId)
                _events.emit(ItemDetailEvent.Deleted)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.emit(ItemDetailEvent.DeleteFailed)
            }
        }
    }
}
