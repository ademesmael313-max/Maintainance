package com.upkeep.app.feature.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.R
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.ReorderDirection
import com.upkeep.app.core.data.RoomRepository
import com.upkeep.app.core.data.RoomWriteResult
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
import kotlinx.coroutines.launch

/** The add/rename room sheet: which room, and what went wrong last time. */
sealed interface RoomDialogState {
    data object None : RoomDialogState
    data class Create(@param:StringRes val errorRes: Int? = null) : RoomDialogState
    data class Rename(
        val roomId: Long,
        val currentName: String,
        @param:StringRes val errorRes: Int? = null,
    ) : RoomDialogState
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val rooms: List<RoomWithItemCount> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val roomDialog: RoomDialogState = RoomDialogState.None,
    val roomPendingDelete: RoomWithItemCount? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && !hasError && rooms.isEmpty() && items.isEmpty()

    val hasRooms: Boolean get() = rooms.isNotEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val roomRepository: RoomRepository,
    itemRepository: ItemRepository,
) : ViewModel() {

    private val reloads = MutableStateFlow(0)
    private val roomDialog = MutableStateFlow<RoomDialogState>(RoomDialogState.None)
    private val roomPendingDelete = MutableStateFlow<RoomWithItemCount?>(null)

    val uiState: StateFlow<HomeUiState> = reloads
        .flatMapLatest {
            combine(
                roomRepository.observeRoomsWithItemCounts(),
                itemRepository.observeItems(),
                roomDialog,
                roomPendingDelete,
            ) { rooms, items, dialog, pendingDelete ->
                HomeUiState(
                    isLoading = false,
                    rooms = rooms,
                    items = items,
                    roomDialog = dialog,
                    roomPendingDelete = pendingDelete,
                )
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

    fun showCreateRoom() {
        roomDialog.value = RoomDialogState.Create()
    }

    fun showRenameRoom(room: RoomWithItemCount) {
        roomDialog.value = RoomDialogState.Rename(roomId = room.id, currentName = room.name)
    }

    fun dismissRoomDialog() {
        roomDialog.value = RoomDialogState.None
    }

    /** Empty and duplicate names are caught here, so the dialog can stay open and say why. */
    fun submitRoomName(name: String) {
        when (val dialog = roomDialog.value) {
            RoomDialogState.None -> Unit

            is RoomDialogState.Create -> viewModelScope.launch {
                when (roomRepository.create(name)) {
                    is RoomWriteResult.Saved -> dismissRoomDialog()
                    RoomWriteResult.BlankName -> {
                        roomDialog.value = RoomDialogState.Create(R.string.room_name_required)
                    }

                    RoomWriteResult.DuplicateName -> {
                        roomDialog.value = RoomDialogState.Create(R.string.room_name_duplicate)
                    }

                    RoomWriteResult.Failed -> {
                        roomDialog.value = RoomDialogState.Create(R.string.save_failed)
                    }
                }
            }

            is RoomDialogState.Rename -> viewModelScope.launch {
                when (roomRepository.rename(dialog.roomId, name)) {
                    is RoomWriteResult.Saved -> dismissRoomDialog()
                    RoomWriteResult.BlankName -> {
                        roomDialog.value = dialog.copy(errorRes = R.string.room_name_required)
                    }

                    RoomWriteResult.DuplicateName -> {
                        roomDialog.value = dialog.copy(errorRes = R.string.room_name_duplicate)
                    }

                    RoomWriteResult.Failed -> {
                        roomDialog.value = dialog.copy(errorRes = R.string.save_failed)
                    }
                }
            }
        }
    }

    fun moveRoom(roomId: Long, earlier: Boolean) {
        viewModelScope.launch {
            roomRepository.move(
                roomId = roomId,
                direction = if (earlier) ReorderDirection.EARLIER else ReorderDirection.LATER,
            )
        }
    }

    fun requestDeleteRoom(room: RoomWithItemCount) {
        roomPendingDelete.value = room
    }

    fun dismissDeleteRoom() {
        roomPendingDelete.value = null
    }

    fun confirmDeleteRoom() {
        val room = roomPendingDelete.value ?: return
        roomPendingDelete.value = null
        viewModelScope.launch {
            roomRepository.delete(room.id)
        }
    }
}
