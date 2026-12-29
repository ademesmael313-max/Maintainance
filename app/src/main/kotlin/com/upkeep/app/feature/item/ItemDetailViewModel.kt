package com.upkeep.app.feature.item

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.navigation.ItemDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface ItemDetailUiState {
    data object Loading : ItemDetailUiState
    data object NotFound : ItemDetailUiState
    data object Error : ItemDetailUiState
    data class Content(val item: ItemEntity) : ItemDetailUiState
}

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    itemRepository: ItemRepository,
) : ViewModel() {

    private val route: ItemDetailRoute = savedStateHandle.toRoute()

    val uiState: StateFlow<ItemDetailUiState> = itemRepository.observeItem(route.itemId)
        .map { item ->
            if (item == null) ItemDetailUiState.NotFound else ItemDetailUiState.Content(item)
        }
        .catch { emit(ItemDetailUiState.Error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ItemDetailUiState.Loading,
        )
}
