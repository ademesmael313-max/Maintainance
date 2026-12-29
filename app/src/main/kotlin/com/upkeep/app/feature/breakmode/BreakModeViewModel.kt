package com.upkeep.app.feature.breakmode

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.database.dao.DocumentWithItem
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.navigation.BreakModeRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * One appliance, on the worst day it has ever had.
 *
 * Everything a technician would ask for in the first thirty seconds — is it still under
 * warranty, what is the serial number, where is the receipt, when was it last serviced and who
 * do I call — assembled from rows the app already has. Nothing here is a new record: break mode
 * is a different view of the same data, which is why it cannot disagree with the item screen.
 */
data class BreakModeContent(
    val item: ItemEntity,
    val roomName: String?,
    val receipts: List<DocumentWithItem>,
    val lastLog: ServiceLogEntity?,
    val lastLogTaskTitle: String?,
) {
    /** Negative once the warranty has run out; null when no end date is recorded. */
    val daysOfWarrantyLeft: Long?
        get() = item.warrantyEndDate?.let { end ->
            ChronoUnit.DAYS.between(LocalDate.now(), end)
        }
}

data class BreakModeUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val content: BreakModeContent? = null,
)

@HiltViewModel
class BreakModeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    itemRepository: ItemRepository,
    taskRepository: TaskRepository,
    documentRepository: DocumentRepository,
) : ViewModel() {

    private val route: BreakModeRoute = savedStateHandle.toRoute()

    val uiState: StateFlow<BreakModeUiState> = combine(
        itemRepository.observeItemWithRoom(route.itemId),
        documentRepository.observeForItem(route.itemId),
        taskRepository.observeLogsForItem(route.itemId),
        taskRepository.observeTasksForItem(route.itemId),
    ) { itemWithRoom, documents, logs, tasks ->
        if (itemWithRoom == null) {
            BreakModeUiState(isLoading = false)
        } else {
            val titles: Map<Long, String> = tasks.associate { task -> task.id to task.title }
            val lastLog = logs.maxByOrNull { log -> log.dateDone }
            BreakModeUiState(
                isLoading = false,
                content = BreakModeContent(
                    item = itemWithRoom.item,
                    roomName = itemWithRoom.roomName,
                    // Only receipts are proof of purchase; a manual in the same stack is not.
                    receipts = documents.filter { row ->
                        row.document.type == DocumentType.RECEIPT
                    },
                    lastLog = lastLog,
                    lastLogTaskTitle = lastLog?.let { log -> titles[log.taskId] },
                ),
            )
        }
    }
        .catch { emit(BreakModeUiState(isLoading = false, hasError = true)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = BreakModeUiState(),
        )
}
