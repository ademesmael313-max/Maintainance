package com.upkeep.app.feature.report

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.RoomRepository
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.cost.CostLedger
import com.upkeep.app.core.report.HandoverComposer
import com.upkeep.app.core.report.HandoverData
import com.upkeep.app.core.report.HandoverItem
import com.upkeep.app.core.report.HandoverOptions
import com.upkeep.app.core.report.HandoverTask
import com.upkeep.app.core.report.ReportWriter
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One-off: the PDF exists and is ready to be handed to the share sheet. */
sealed interface ReportEvent {
    data class Ready(val uri: Uri) : ReportEvent
}

data class ReportUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val options: HandoverOptions = HandoverOptions(),
    val itemCount: Int = 0,
    val roomCount: Int = 0,
    val documentCount: Int = 0,
    val isBuilding: Boolean = false,
    val buildFailed: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && itemCount == 0
}

/**
 * The handover report: what goes in is the user's choice, what comes out is a PDF.
 *
 * The screen only ever sees counts; the whole document is assembled at the moment the user asks
 * for it, from one snapshot of each flow, so a report can never be half of yesterday's data and
 * half of today's.
 */
@HiltViewModel
class ReportViewModel @Inject constructor(
    private val itemRepository: ItemRepository,
    private val taskRepository: TaskRepository,
    private val documentRepository: DocumentRepository,
    private val roomRepository: RoomRepository,
    private val reportWriter: ReportWriter,
) : ViewModel() {

    private val options = MutableStateFlow(HandoverOptions())

    private val _events = MutableSharedFlow<ReportEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<ReportEvent> = _events.asSharedFlow()

    private val _buildState = MutableStateFlow(BuildState())
    private val buildState: StateFlow<BuildState> = _buildState.asStateFlow()

    private data class BuildState(
        val isBuilding: Boolean = false,
        val buildFailed: Boolean = false,
    )

    private val counts: StateFlow<Counts> = combine(
        itemRepository.observeItems(),
        taskRepository.observeAllTasks(),
        documentRepository.observeVault(),
        roomRepository.observeRooms(),
    ) { items, tasks, documents, rooms ->
        Counts(
            itemCount = items.size,
            roomCount = rooms.size,
            documentCount = documents.size,
            taskCount = tasks.size,
        )
    }
        .catch { emit(Counts(failed = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Counts())

    private data class Counts(
        val itemCount: Int = 0,
        val roomCount: Int = 0,
        val documentCount: Int = 0,
        val taskCount: Int = 0,
        val failed: Boolean = false,
    )

    val uiState: StateFlow<ReportUiState> = combine(
        counts,
        options,
        buildState,
    ) { current, chosen, building ->
        ReportUiState(
            isLoading = false,
            hasError = current.failed,
            options = chosen,
            itemCount = current.itemCount,
            roomCount = current.roomCount,
            documentCount = current.documentCount,
            isBuilding = building.isBuilding,
            buildFailed = building.buildFailed,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReportUiState(),
        )

    fun setIncludeSerials(value: Boolean) = update { it.copy(includeSerials = value) }

    fun setIncludeTasks(value: Boolean) = update { it.copy(includeTasks = value) }

    fun setIncludeMoney(value: Boolean) = update { it.copy(includeMoney = value) }

    fun setIncludeDocuments(value: Boolean) = update { it.copy(includeDocuments = value) }

    fun setIncludeContacts(value: Boolean) = update { it.copy(includeContacts = value) }

    private fun update(change: (HandoverOptions) -> HandoverOptions) {
        options.update(change)
    }

    /** Builds the PDF and reports the URI back; nothing is written unless the user asked. */
    fun build() {
        if (_buildState.value.isBuilding) return
        _buildState.update { it.copy(isBuilding = true, buildFailed = false) }

        viewModelScope.launch {
            val outcome = runCatching {
                val data = snapshot()
                val sections = HandoverComposer.compose(
                    data = data,
                    options = options.value,
                    formatDate = ::formatDate,
                )
                val file = reportWriter.write(sections)
                reportWriter.uriFor(file)
            }

            _buildState.update { it.copy(isBuilding = false, buildFailed = outcome.isFailure) }
            outcome.getOrNull()?.let { uri -> _events.emit(ReportEvent.Ready(uri)) }
        }
    }

    private suspend fun snapshot(): HandoverData {
        val items = itemRepository.observeItems().first()
        val rooms = roomRepository.observeRooms().first()
        val tasks = taskRepository.observeAllTasks().first()
        val documents = documentRepository.observeVault().first()
        val costs = taskRepository.observeCostLedger().first()

        val roomNames = rooms.associate { room -> room.id to room.name }
        val tasksByItem: Map<Long, List<TaskEntity>> = tasks
            .filter { task -> task.itemId != null }
            .groupBy { task -> task.itemId!! }
        val documentsByItem = documents.groupBy { row -> row.document.itemId }
        val spendByItem = costs
            .filter { line -> line.itemId != null }
            .groupBy { line -> line.itemId!! }
            .mapValues { (_, group) -> CostLedger.totals(group) }

        return HandoverData(
            generatedOn = LocalDate.now(),
            roomCount = rooms.size,
            items = items.map { item ->
                HandoverItem(
                    name = item.name,
                    roomName = item.roomId?.let { id -> roomNames[id] },
                    brand = item.brand,
                    model = item.model,
                    serialNumber = item.serialNumber,
                    purchaseDate = item.purchaseDate,
                    warrantyEndDate = item.warrantyEndDate,
                    technicianContact = item.technicianContact,
                    notes = item.notes,
                    tasks = tasksByItem[item.id]
                        .orEmpty()
                        .sortedBy { task -> task.nextDueDate }
                        .map { task -> HandoverTask(task.title, task.nextDueDate) },
                    documentCount = documentsByItem[item.id]?.size ?: 0,
                    spent = spendByItem[item.id].orEmpty(),
                )
            },
        )
    }
}
