package com.upkeep.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.RoomRepository
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.model.RoomWithItemCount
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val rooms: List<RoomWithItemCount> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
) {
    val isEmpty: Boolean
        get() = !isLoading && !hasError && rooms.isEmpty() && items.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    roomRepository: RoomRepository,
    itemRepository: ItemRepository,
) : ViewModel() {

    private val reloads = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = reloads
        .flatMapLatest {
            combine(
                roomRepository.observeRoomsWithItemCounts(),
                itemRepository.observeItems(),
            ) { rooms, items ->
                HomeUiState(isLoading = false, rooms = rooms, items = items)
            }.catch { emit(HomeUiState(isLoading = false, hasError = true)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = HomeUiState(),
        )

    /** Re-subscribes to the database after a read failure. */
    fun retry() {
        reloads.update { attempt -> attempt + 1 }
    }
}
