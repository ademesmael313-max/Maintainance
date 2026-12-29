package com.upkeep.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.data.local.model.RoomWithItemCount
import com.upkeep.app.data.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Content(
        val rooms: List<RoomWithItemCount>,
        val itemCount: Int,
    ) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    roomRepository: RoomRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = roomRepository.observeRoomsWithItemCounts()
        .map { rooms ->
            if (rooms.isEmpty()) {
                HomeUiState.Empty
            } else {
                HomeUiState.Content(
                    rooms = rooms,
                    itemCount = rooms.sumOf { it.itemCount },
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = HomeUiState.Loading,
        )
}
