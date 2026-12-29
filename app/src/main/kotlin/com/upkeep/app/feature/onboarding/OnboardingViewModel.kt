package com.upkeep.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.data.local.entity.ItemCategory
import com.upkeep.app.data.local.entity.ItemEntity
import com.upkeep.app.data.local.entity.RoomIcon
import com.upkeep.app.data.repository.ItemRepository
import com.upkeep.app.data.repository.RoomRepository
import com.upkeep.app.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val selectedIds: Set<String> = emptySet(),
    val isSaving: Boolean = false,
)

/** A template already resolved to display text by the UI, ready to insert. */
data class OnboardingDraft(
    val name: String,
    val roomName: String,
    val roomIcon: RoomIcon,
    val category: ItemCategory,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val roomRepository: RoomRepository,
    private val itemRepository: ItemRepository,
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

    /**
     * Onboarding is skippable, so nothing here may block the user. If a write fails the
     * screen simply stays put with the selection intact and they can try again.
     */
    fun complete(drafts: List<OnboardingDraft>) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            try {
                drafts.forEach { draft ->
                    val roomId = roomRepository.getOrCreate(
                        name = draft.roomName,
                        icon = draft.roomIcon,
                    )
                    itemRepository.addItem(
                        ItemEntity(
                            name = draft.name,
                            category = draft.category,
                            roomId = roomId,
                        ),
                    )
                }
                settingsRepository.setOnboardingCompleted(true)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                // Nothing is rolled back: rooms and items are independent inserts, the user
                // keeps whatever landed and can simply try again.
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun skip() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
        }
    }
}
