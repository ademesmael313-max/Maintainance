package com.upkeep.app.feature.item

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.billing.EntitlementStore
import com.upkeep.app.core.common.formatMoneyForInput
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.PhotoStore
import com.upkeep.app.core.data.RoomRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.model.FreeTier
import com.upkeep.app.core.model.ItemCategory
import com.upkeep.app.navigation.ItemEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything on the form. Only [name] is required. */
data class ItemForm(
    val name: String = "",
    val category: ItemCategory = ItemCategory.OTHER,
    val roomId: Long? = null,
    val brand: String = "",
    val model: String = "",
    val serial: String = "",
    val purchaseDate: LocalDate? = null,
    val price: String = "",
    val warrantyEndDate: LocalDate? = null,
    val notes: String = "",
    val technicianContact: String = "",
    val photoPath: String? = null,
)

data class ItemEditorUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val itemId: Long = 0L,
    val form: ItemForm = ItemForm(),
    val initialForm: ItemForm = ItemForm(),
    val rooms: List<RoomEntity> = emptyList(),
    val currencyCode: String = "USD",
    val showNameError: Boolean = false,
    val priceError: Boolean = false,
    val warrantyError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val savedItemId: Long? = null,
    /** True when the save created a new row, so the caller knows where to navigate. */
    val savedAsNew: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val isDeleted: Boolean = false,
    /**
     * The free library is full. Nothing was saved and nothing was lost: the form keeps its
     * contents, and the user can delete something or unlock.
     */
    val limitReached: Boolean = false,
) {
    /**
     * Dirty means "differs from what was loaded or last saved", so opening an editor and
     * backing straight out never nags the user.
     */
    val isDirty: Boolean get() = form != initialForm
}

@HiltViewModel
class ItemEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val itemRepository: ItemRepository,
    roomRepository: RoomRepository,
    settingsRepository: SettingsRepository,
    private val photoStore: PhotoStore,
    private val entitlementStore: EntitlementStore,
) : ViewModel() {

    private val route: ItemEditorRoute = savedStateHandle.toRoute()

    private val _uiState = MutableStateFlow(ItemEditorUiState())
    val uiState: StateFlow<ItemEditorUiState> = _uiState.asStateFlow()

    /** The photo the row had when the editor opened, so a replaced file can be unlinked. */
    private var storedPhotoPath: String? = null
    private var existing: ItemEntity? = null

    init {
        viewModelScope.launch {
            val currency = settingsRepository.settings.first().currencyCode
            val rooms = roomRepository.observeRooms().first()
            val item = if (route.itemId != 0L) itemRepository.getItem(route.itemId) else null

            if (route.itemId != 0L && item == null) {
                // The row vanished under us (deleted elsewhere): start a fresh form rather
                // than trapping the user in an editor that can never save.
                val empty = ItemForm()
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isNew = true,
                        itemId = 0L,
                        form = empty,
                        initialForm = empty,
                        rooms = rooms,
                        currencyCode = currency,
                    )
                }
                return@launch
            }

            val form = if (item != null) {
                existing = item
                storedPhotoPath = item.photoPath
                ItemForm(
                    name = item.name,
                    category = item.category,
                    roomId = item.roomId,
                    brand = item.brand.orEmpty(),
                    model = item.model.orEmpty(),
                    serial = item.serialNumber.orEmpty(),
                    purchaseDate = item.purchaseDate,
                    price = item.priceMinor?.let { minor ->
                        formatMoneyForInput(minor, item.currencyCode ?: currency)
                    }.orEmpty(),
                    warrantyEndDate = item.warrantyEndDate,
                    notes = item.notes.orEmpty(),
                    technicianContact = item.technicianContact.orEmpty(),
                    photoPath = item.photoPath,
                )
            } else {
                ItemForm(roomId = route.roomId.takeIf { id -> id != 0L })
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isNew = item == null,
                    itemId = item?.id ?: 0L,
                    form = form,
                    initialForm = form,
                    rooms = rooms,
                    currencyCode = currency,
                )
            }
        }
    }

    fun updateName(value: String) = updateForm({ it.copy(name = value) }, resetNameError = true)

    fun updateBrand(value: String) = updateForm { it.copy(brand = value) }

    fun updateModel(value: String) = updateForm { it.copy(model = value) }

    fun updateSerial(value: String) = updateForm { it.copy(serial = value) }

    fun updateNotes(value: String) = updateForm { it.copy(notes = value) }

    fun updateTechnicianContact(value: String) =
        updateForm { it.copy(technicianContact = value) }

    fun updatePrice(value: String) =
        updateForm({ it.copy(price = value) }, resetPriceError = true)

    fun updateCategory(category: ItemCategory) = updateForm { it.copy(category = category) }

    fun updateRoom(roomId: Long?) = updateForm { it.copy(roomId = roomId) }

    fun updatePurchaseDate(date: LocalDate?) =
        updateForm({ it.copy(purchaseDate = date) }, resetWarrantyError = true)

    fun updateWarrantyEnd(date: LocalDate?) =
        updateForm({ it.copy(warrantyEndDate = date) }, resetWarrantyError = true)

    fun removePhoto() = updateForm { it.copy(photoPath = null) }

    /** Copies the picked image into private storage; the database only ever stores the path. */
    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val path = photoStore.saveFrom(uri) ?: return@launch
            updateForm { it.copy(photoPath = path) }
        }
    }

    private fun updateForm(
        transform: (ItemForm) -> ItemForm,
        resetNameError: Boolean = false,
        resetPriceError: Boolean = false,
        resetWarrantyError: Boolean = false,
    ) {
        _uiState.update { state ->
            state.copy(
                form = transform(state.form),
                showNameError = if (resetNameError) false else state.showNameError,
                priceError = if (resetPriceError) false else state.priceError,
                warrantyError = if (resetWarrantyError) false else state.warrantyError,
            )
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val form = state.form
        val name = form.name.trim()

        if (name.isEmpty()) {
            _uiState.update { it.copy(showNameError = true) }
            return
        }

        val priceText = form.price.trim()
        val priceMinor = if (priceText.isEmpty()) {
            null
        } else {
            parseMoneyToMinor(priceText, state.currencyCode)
        }
        if (priceText.isNotEmpty() && priceMinor == null) {
            _uiState.update { it.copy(priceError = true) }
            return
        }

        val purchaseDate = form.purchaseDate
        val warrantyEnd = form.warrantyEndDate
        if (purchaseDate != null && warrantyEnd != null && warrantyEnd.isBefore(purchaseDate)) {
            _uiState.update { it.copy(warrantyError = true) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveFailed = false, limitReached = false) }
            try {
                // The limit is on creating, and only on creating: an edit of an existing row
                // never looks at the count, so a full free library can still be maintained.
                if (state.itemId == 0L) {
                    val isPro = entitlementStore.entitlement.first().isPro
                    val itemCount = itemRepository.getItemCount()
                    if (!FreeTier.allowsNewItem(isPro = isPro, itemCount = itemCount)) {
                        _uiState.update { it.copy(isSaving = false, limitReached = true) }
                        return@launch
                    }
                }

                val entity = ItemEntity(
                    id = state.itemId,
                    name = name,
                    category = form.category,
                    roomId = form.roomId,
                    brand = form.brand.trim().ifBlank { null },
                    model = form.model.trim().ifBlank { null },
                    serialNumber = form.serial.trim().ifBlank { null },
                    purchaseDate = purchaseDate,
                    priceMinor = priceMinor,
                    currencyCode = if (priceMinor != null) state.currencyCode else null,
                    // Not on the form yet; carried through so an edit never wipes it.
                    store = existing?.store,
                    warrantyEndDate = warrantyEnd,
                    photoPath = form.photoPath,
                    notes = form.notes.trim().ifBlank { null },
                    technicianContact = form.technicianContact.trim().ifBlank { null },
                )
                val id = itemRepository.saveItem(entity)

                val previousPhoto = storedPhotoPath
                if (previousPhoto != null && previousPhoto != entity.photoPath) {
                    photoStore.delete(previousPhoto)
                }
                storedPhotoPath = entity.photoPath

                _uiState.update { current ->
                    current.copy(
                        isSaving = false,
                        isNew = false,
                        itemId = id,
                        initialForm = form,
                        savedItemId = id,
                        savedAsNew = state.itemId == 0L,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    fun requestDelete() {
        if (_uiState.value.isNew) return
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun dismissDelete() = _uiState.update { it.copy(showDeleteDialog = false) }

    fun confirmDelete() {
        val id = _uiState.value.itemId
        if (id == 0L) return
        viewModelScope.launch {
            _uiState.update { it.copy(showDeleteDialog = false, isSaving = true) }
            try {
                itemRepository.deleteItem(id)
                storedPhotoPath = null
                _uiState.update { it.copy(isSaving = false, isDeleted = true) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }
}
