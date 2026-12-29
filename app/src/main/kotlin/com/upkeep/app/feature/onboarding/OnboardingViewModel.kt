package com.upkeep.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.RoomRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.Interval
import com.upkeep.app.core.model.ItemCategory
import com.upkeep.app.core.model.RoomIcon
import com.upkeep.app.core.model.recurrence.RecurrenceCalculator
import com.upkeep.app.core.model.recurrence.RecurrenceSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pick things, then review the reminders before anything is written. */
enum class OnboardingStep { PICK, REVIEW }

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.PICK,
    val selectedIds: Set<String> = emptySet(),
    /** Per-template edits made during review, keyed by template id. */
    val intervals: Map<String, Interval> = emptyMap(),
    val taskTitles: Map<String, String> = emptyMap(),
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
)

/** A template resolved to display text by the UI, ready to insert. */
data class OnboardingDraft(
    val templateId: String,
    val name: String,
    val roomName: String,
    val roomIcon: RoomIcon,
    val category: ItemCategory,
    val taskTitle: String,
    val interval: Interval,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val roomRepository: RoomRepository,
    private val itemRepository: ItemRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun toggle(id: String) {
        _uiState.update { state ->
            state.copy(
                selectedIds = if (id in state.selectedIds) {
                    state.selectedIds - id
                } else {
                    state.selectedIds + id
                },
            )
        }
    }

    fun showReview() {
        if (_uiState.value.selectedIds.isEmpty()) return
        _uiState.update { it.copy(step = OnboardingStep.REVIEW) }
    }

    fun backToPick() {
        _uiState.update { it.copy(step = OnboardingStep.PICK) }
    }

    fun updateTask(templateId: String, title: String, interval: Interval) {
        _uiState.update { state ->
            state.copy(
                taskTitles = state.taskTitles + (templateId to title),
                intervals = state.intervals + (templateId to interval),
            )
        }
    }

    /**
     * Onboarding is skippable, so nothing here may block the user. Rooms are created on
     * demand, and each item is written with its suggested task. If a write fails the review
     * step stays put with the edits intact and the user can press the button again; already
     * written rows are never duplicated because rooms are looked up by name.
     */
    fun complete(drafts: List<OnboardingDraft>) {
        if (_uiState.value.isSaving || drafts.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveFailed = false) }
            try {
                val today = LocalDate.now()
                drafts.forEach { draft ->
                    val roomId = roomRepository.getOrCreate(
                        name = draft.roomName,
                        icon = draft.roomIcon,
                    )
                    val itemId = itemRepository.addItem(
                        ItemEntity(
                            name = draft.name,
                            category = draft.category,
                            roomId = roomId,
                        ),
                    )
                    val schedule = RecurrenceSchedule(
                        interval = draft.interval,
                        fixed = false,
                        anchorDate = today,
                    )
                    taskRepository.saveTask(
                        TaskEntity(
                            itemId = itemId,
                            title = draft.taskTitle,
                            intervalValue = draft.interval.value,
                            intervalUnit = draft.interval.unit,
                            nextDueDate = RecurrenceCalculator.firstDueDate(schedule, today),
                        ),
                    )
                }
                settingsRepository.setOnboardingCompleted(true)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    fun skip() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
        }
    }
}

/** The default a review row falls back to when the user has not changed anything. */
fun ApplianceTemplate.intervalOrDefault(state: OnboardingUiState): Interval =
    state.intervals[id] ?: interval
