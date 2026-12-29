package com.upkeep.app.feature.document

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.common.formatMoneyForInput
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.DocumentStore
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TextRecogniser
import com.upkeep.app.core.database.entity.DocumentEntity
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.receipt.ReceiptParser
import com.upkeep.app.core.model.receipt.ReceiptSuggestions
import com.upkeep.app.feature.vault.VaultItemOption
import com.upkeep.app.navigation.DocumentEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Why a pick was refused. Each one has a sentence next to it in the UI. */
enum class CopyFailure {
    UNSUPPORTED_TYPE,
    TOO_LARGE,
    UNREADABLE,
}

/** How the text recognition went, so the form can say so instead of staying silent. */
enum class RecognitionState {
    IDLE,
    RUNNING,
    DONE,

    /** The recogniser ran and found nothing legible. */
    EMPTY,
}

enum class EditorFieldError {
    NO_ITEM,
    BAD_TOTAL,
}

data class DocumentEditorUiState(
    val isLoading: Boolean = true,
    val documentId: Long = 0L,
    val isCopying: Boolean = false,
    val copyFailure: CopyFailure? = null,
    val items: List<VaultItemOption> = emptyList(),
    val itemId: Long? = null,
    val type: DocumentType = DocumentType.RECEIPT,
    val storeName: String = "",
    val totalText: String = "",
    val currencyCode: String = "USD",
    val documentDate: LocalDate? = null,
    val addedAt: LocalDate = LocalDate.now(),
    val filePath: String? = null,
    val mimeType: String? = null,
    val thumbnailPath: String? = null,
    val sizeBytes: Long = 0L,
    val pageCount: Int = 1,
    val source: DocumentSource = DocumentSource.FILE,
    val recognizedText: String? = null,
    val recognition: RecognitionState = RecognitionState.IDLE,
    val suggestions: ReceiptSuggestions = ReceiptSuggestions(),
    val fieldError: EditorFieldError? = null,
    val isSaving: Boolean = false,
) {
    val isNew: Boolean get() = documentId == 0L
    val hasFile: Boolean get() = filePath != null
    val canSave: Boolean get() = itemId != null && hasFile && !isSaving && !isCopying
    val hasSuggestions: Boolean get() = !suggestions.isEmpty
}

sealed interface EditorEvent {
    data class Saved(val documentId: Long) : EditorEvent
    data object Failed : EditorEvent
}

/**
 * Adding a document: copy it, look at it, suggest what it says, and let the user confirm.
 *
 * Nothing about the file touches the main thread — the copy, the thumbnail, the page count and
 * the recognition all run in the store and the recogniser — and nothing is saved until the user
 * says so. A document that is never saved has its copied file deleted, so backing out of the
 * editor leaves the disk exactly as it found it.
 */
@HiltViewModel
class DocumentEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val itemRepository: ItemRepository,
    private val documentStore: DocumentStore,
    private val textRecogniser: TextRecogniser,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val route: DocumentEditorRoute = savedStateHandle.toRoute()

    private val _uiState = MutableStateFlow(DocumentEditorUiState())
    val uiState: StateFlow<DocumentEditorUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<EditorEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<EditorEvent> = _events.asSharedFlow()

    /** True once the row exists, so the file must not be deleted on the way out. */
    private var saved = false

    /**
     * Cleanup after the view model is gone — a scope of its own because the view model's scope is
     * already cancelled by then. Two unlinks; the startup sweep is the safety net either way.
     */
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        viewModelScope.launch {
            val items = itemRepository.observeItems().first().map { item ->
                VaultItemOption(item.id, item.name)
            }
            val existing = if (route.documentId != 0L) {
                documentRepository.getDocument(route.documentId)
            } else {
                null
            }
            val settings = runCatching { settingsRepository.settings.first() }.getOrNull()

            _uiState.value = if (existing != null) {
                existing.toEditorState(items)
            } else {
                DocumentEditorUiState(
                    isLoading = false,
                    items = items,
                    itemId = route.itemId.takeIf { it != 0L },
                    currencyCode = settings?.currencyCode ?: "USD",
                )
            }
        }
    }

    fun setItem(itemId: Long) {
        _uiState.value = _uiState.value.copy(itemId = itemId, fieldError = null)
    }

    fun setType(type: DocumentType) {
        _uiState.value = _uiState.value.copy(type = type)
    }

    fun setStoreName(value: String) {
        _uiState.value = _uiState.value.copy(storeName = value)
    }

    fun setTotalText(value: String) {
        _uiState.value = _uiState.value.copy(totalText = value, fieldError = null)
    }

    fun setDate(date: LocalDate?) {
        _uiState.value = _uiState.value.copy(documentDate = date)
    }

    // --------------------------------------------------------- suggestions
    //
    // Each one is offered, never applied: the recogniser is a helpful guess, the user is the
    // record. Confirming a suggestion also removes it from the list, so the same guess cannot be
    // applied twice after an edit.

    fun useStoreSuggestion() {
        val suggestion = _uiState.value.suggestions.store ?: return
        _uiState.value = _uiState.value.copy(
            storeName = suggestion,
            suggestions = _uiState.value.suggestions.copy(store = null),
        )
    }

    fun useDateSuggestion() {
        val suggestion = _uiState.value.suggestions.date ?: return
        _uiState.value = _uiState.value.copy(
            documentDate = suggestion,
            suggestions = _uiState.value.suggestions.copy(date = null),
        )
    }

    fun useTotalSuggestion() {
        val suggestions = _uiState.value.suggestions
        val suggestion = suggestions.totalMinor ?: return
        _uiState.value = _uiState.value.copy(
            totalText = formatMoneyForInput(suggestion, suggestions.currencyCode ?: _uiState.value.currencyCode),
            currencyCode = suggestions.currencyCode ?: _uiState.value.currencyCode,
            suggestions = suggestions.copy(totalMinor = null),
            fieldError = null,
        )
    }

    // ----------------------------------------------------------- the file

    /**
     * A picked file. [uri] is null when the picker was cancelled, in which case nothing at all
     * happens — no copy, no temp file, nothing to clean up.
     */
    fun onPicked(
        uri: Uri?,
        source: DocumentSource,
        reportedMimeType: String? = null,
        displayName: String? = null,
    ) {
        if (uri == null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isCopying = true,
                copyFailure = null,
                recognition = RecognitionState.IDLE,
            )

            val picked = documentStore.inspect(uri, displayName)
            if (picked == null) {
                _uiState.value = _uiState.value.copy(
                    isCopying = false,
                    copyFailure = CopyFailure.UNSUPPORTED_TYPE,
                )
                return@launch
            }
            if (picked.isTooLarge) {
                _uiState.value = _uiState.value.copy(
                    isCopying = false,
                    copyFailure = CopyFailure.TOO_LARGE,
                )
                return@launch
            }

            val copied = documentStore.copyFrom(
                uri = uri,
                reportedMimeType = picked.mimeType,
                displayName = picked.displayName,
            )
            if (copied == null) {
                _uiState.value = _uiState.value.copy(
                    isCopying = false,
                    copyFailure = CopyFailure.UNREADABLE,
                )
                return@launch
            }

            // Replacing a pick: the previous copy belongs to nobody now.
            discardFile(_uiState.value.filePath, _uiState.value.thumbnailPath)

            val pageCount = documentStore.pageCount(copied.filePath, copied.mimeType)
            val thumbnail = documentStore.createThumbnail(copied.filePath, copied.mimeType)

            _uiState.value = _uiState.value.copy(
                isCopying = false,
                copyFailure = null,
                filePath = copied.filePath,
                mimeType = copied.mimeType,
                sizeBytes = copied.sizeBytes,
                pageCount = pageCount,
                thumbnailPath = thumbnail,
                source = source,
                recognition = RecognitionState.RUNNING,
            )

            recognise(copied.filePath, copied.mimeType)
        }
    }

    private suspend fun recognise(filePath: String, mimeType: String) {
        val text = textRecogniser.recognise(filePath, mimeType)
        _uiState.value = _uiState.value.copy(
            recognizedText = text,
            recognition = if (text == null) RecognitionState.EMPTY else RecognitionState.DONE,
            suggestions = text?.let { value -> ReceiptParser.suggest(value, LocalDate.now()) }
                ?: ReceiptSuggestions(),
        )
    }

    // ------------------------------------------------------------- saving

    fun save() {
        val state = _uiState.value
        val itemId = state.itemId
        if (itemId == null) {
            _uiState.value = state.copy(fieldError = EditorFieldError.NO_ITEM)
            return
        }
        val filePath = state.filePath ?: return
        val mimeType = state.mimeType ?: return

        val trimmedTotal = state.totalText.trim()
        val totalMinor = if (trimmedTotal.isEmpty()) {
            null
        } else {
            parseMoneyToMinor(trimmedTotal, state.currencyCode)
        }
        if (trimmedTotal.isNotEmpty() && totalMinor == null) {
            _uiState.value = state.copy(fieldError = EditorFieldError.BAD_TOTAL)
            return
        }

        _uiState.value = state.copy(isSaving = true, fieldError = null)

        viewModelScope.launch {
            try {
                val entity = DocumentEntity(
                    id = state.documentId,
                    itemId = itemId,
                    type = state.type,
                    filePath = filePath,
                    mimeType = mimeType,
                    sizeBytes = state.sizeBytes,
                    pageCount = state.pageCount.coerceAtLeast(1),
                    source = state.source,
                    thumbnailPath = state.thumbnailPath,
                    storeName = state.storeName.trim().ifBlank { null },
                    documentDate = state.documentDate,
                    totalMinor = totalMinor,
                    currencyCode = if (totalMinor == null) null else state.currencyCode,
                    recognizedText = state.recognizedText,
                    addedAt = if (state.isNew) LocalDate.now() else state.addedAt,
                )
                val id = documentRepository.saveDocument(entity)
                saved = true
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.emit(EditorEvent.Saved(id))
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.emit(EditorEvent.Failed)
            }
        }
    }

    private fun discardFile(filePath: String?, thumbnailPath: String?) {
        if (filePath == null && thumbnailPath == null) return
        cleanupScope.launch {
            documentStore.delete(filePath)
            documentStore.delete(thumbnailPath)
        }
    }

    override fun onCleared() {
        // An edit never owns the file it points at, and a saved document owns its own copy:
        // only a new, unsaved document has a file to clean up.
        if (!saved && _uiState.value.isNew) {
            discardFile(_uiState.value.filePath, _uiState.value.thumbnailPath)
        }
        super.onCleared()
    }

    private fun DocumentEntity.toEditorState(items: List<VaultItemOption>) =
        DocumentEditorUiState(
            isLoading = false,
            documentId = id,
            items = items,
            itemId = itemId,
            type = type,
            storeName = storeName.orEmpty(),
            totalText = totalMinor
                ?.let { minor -> formatMoneyForInput(minor, currencyCode ?: "USD") }
                .orEmpty(),
            currencyCode = currencyCode ?: "USD",
            documentDate = documentDate,
            filePath = filePath,
            mimeType = mimeType,
            thumbnailPath = thumbnailPath,
            sizeBytes = sizeBytes,
            pageCount = pageCount,
            source = source,
            recognizedText = recognizedText,
            recognition = if (recognizedText.isNullOrBlank()) {
                RecognitionState.IDLE
            } else {
                RecognitionState.DONE
            },
            addedAt = addedAt,
        )
}
