package com.upkeep.app.feature.timeline

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.data.PhotoStore
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TaskCompletion
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.data.TaskSnooze
import com.upkeep.app.core.model.timeline.HealthScore
import com.upkeep.app.core.model.timeline.SnoozeOption
import com.upkeep.app.core.model.timeline.TimelineGrouper
import com.upkeep.app.core.model.timeline.TimelineMonth
import com.upkeep.app.core.model.timeline.TimelineSection
import com.upkeep.app.core.model.timeline.TimelineTask
import com.upkeep.app.core.model.timeline.snoozeTarget
import com.upkeep.app.feature.completion.CompletionDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TimelineUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val sections: List<TimelineSection> = emptyList(),
    val months: List<TimelineMonth> = emptyList(),
    val health: HealthScore = HealthScore(activeTasks = 0, overdueTasks = 0),
    val currencyCode: String = "USD",
    val completionTarget: TimelineTask? = null,
    val snoozeTarget: TimelineTask? = null,
) {
    val hasTasks: Boolean get() = health.hasTasks
    val isQuiet: Boolean get() = !isLoading && !hasError && hasTasks && sections.isEmpty()
}

/** One-off results worth a snackbar, with everything Undo needs. */
sealed interface TimelineEvent {
    data class Completed(val completion: TaskCompletion) : TimelineEvent
    data class Snoozed(val snooze: TaskSnooze) : TimelineEvent
    data object Failed : TimelineEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TimelineViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val photoStore: PhotoStore,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private data class Snapshot(
        val today: LocalDate,
        val sections: List<TimelineSection>,
        val months: List<TimelineMonth>,
        val health: HealthScore,
        val currencyCode: String,
    )

    /**
     * "Today" is state, not a call to the clock inside composition: the screen refreshes it
     * whenever the app returns to the foreground, so a device whose date was changed regroups
     * the list immediately.
     */
    private val today = MutableStateFlow(LocalDate.now())
    private val completionTarget = MutableStateFlow<TimelineTask?>(null)
    private val snoozeSelection = MutableStateFlow<TimelineTask?>(null)

    private val _events = MutableSharedFlow<TimelineEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<TimelineEvent> = _events.asSharedFlow()

    private val snapshots: Flow<Snapshot?> = today
        .flatMapLatest { date ->
            combine(
                taskRepository.observeTimeline(TimelineGrouper.windowEnd(date)),
                taskRepository.observeCounts(date),
                settingsRepository.settings,
            ) { tasks, counts, settings ->
                Snapshot(
                    today = date,
                    sections = TimelineGrouper.sections(tasks, date),
                    months = TimelineGrouper.months(tasks, date),
                    health = HealthScore(
                        activeTasks = counts.total,
                        overdueTasks = counts.overdue,
                    ),
                    currencyCode = settings.currencyCode,
                )
            }
        }
        .catch { emit(null) }

    val uiState: StateFlow<TimelineUiState> =
        combine(snapshots, completionTarget, snoozeSelection) { snapshot, completion, snooze ->
            if (snapshot == null) {
                TimelineUiState(isLoading = false, hasError = true)
            } else {
                TimelineUiState(
                    isLoading = false,
                    today = snapshot.today,
                    sections = snapshot.sections,
                    months = snapshot.months,
                    health = snapshot.health,
                    currencyCode = snapshot.currencyCode,
                    completionTarget = completion,
                    snoozeTarget = snooze,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = TimelineUiState(),
        )

    /** Called on resume: the device date may have moved, and so must the groups. */
    fun refreshToday() {
        today.value = LocalDate.now()
    }

    fun retry() = refreshToday()

    fun showCompletion(task: TimelineTask) {
        completionTarget.value = task
    }

    fun dismissCompletion() {
        completionTarget.value = null
    }

    /** From the sheet: everything the user typed, all optional. */
    fun complete(draft: CompletionDraft) {
        val task = completionTarget.value ?: return
        completionTarget.value = null
        val currency = uiState.value.currencyCode

        viewModelScope.launch {
            try {
                val photoPath = draft.photoUri?.let { uri: Uri -> photoStore.saveFrom(uri) }
                val costMinor = draft.costText
                    .takeIf { it.isNotBlank() }
                    ?.let { text -> parseMoneyToMinor(text, currency) }

                val completion = taskRepository.completeTask(
                    taskId = task.id,
                    completedOn = draft.doneOn,
                    costMinor = costMinor,
                    performedBy = draft.performedBy.ifBlank { null },
                    note = draft.note.ifBlank { null },
                    photoPath = photoPath,
                )
                _events.emit(
                    if (completion != null) TimelineEvent.Completed(completion) else TimelineEvent.Failed,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.emit(TimelineEvent.Failed)
            }
        }
    }

    /** The one-tap path: done today, nothing else recorded. */
    fun completeNow(task: TimelineTask) {
        viewModelScope.launch {
            try {
                val completion = taskRepository.completeTask(
                    taskId = task.id,
                    completedOn = LocalDate.now(),
                    currencyCode = uiState.value.currencyCode,
                )
                _events.emit(
                    if (completion != null) TimelineEvent.Completed(completion) else TimelineEvent.Failed,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.emit(TimelineEvent.Failed)
            }
        }
    }

    fun showSnooze(task: TimelineTask) {
        snoozeSelection.value = task
    }

    fun dismissSnooze() {
        snoozeSelection.value = null
    }

    fun snooze(task: TimelineTask, option: SnoozeOption) {
        snoozeSelection.value = null
        viewModelScope.launch {
            try {
                val target = snoozeTarget(task.dueDate, LocalDate.now(), option)
                val snooze = taskRepository.snoozeTask(task.id, target)
                _events.emit(
                    if (snooze != null) TimelineEvent.Snoozed(snooze) else TimelineEvent.Failed,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.emit(TimelineEvent.Failed)
            }
        }
    }

    fun undoCompletion(completion: TaskCompletion) {
        viewModelScope.launch {
            runCatching { taskRepository.undoCompletion(completion) }
        }
    }

    fun undoSnooze(snooze: TaskSnooze) {
        viewModelScope.launch {
            runCatching { taskRepository.undoSnooze(snooze) }
        }
    }
}
