package com.upkeep.app.feature.document

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.DocumentStore
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.document.DocumentMeta
import com.upkeep.app.navigation.DocumentViewerRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ViewerDocument(
    val id: Long,
    val type: DocumentType,
    val mimeType: String,
    val filePath: String,
    val itemId: Long,
    val itemName: String,
    val storeName: String?,
    val documentDate: LocalDate?,
    val addedAt: LocalDate,
    val totalMinor: Long?,
    val currencyCode: String?,
    val pageCount: Int,
    val source: DocumentSource,
    val sizeBytes: Long,
    val recognizedText: String?,
) {
    val isPdf: Boolean get() = DocumentMeta.isPdf(mimeType)
    val hasMultiplePages: Boolean get() = pageCount > 1
}

data class DocumentViewerUiState(
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val document: ViewerDocument? = null,
    val pageIndex: Int = 0,
    /** Rendered page for a PDF; images are drawn straight from the file by the viewer. */
    val pageBitmap: ImageBitmap? = null,
    val isRendering: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val isDeleting: Boolean = false,
    val deleted: Boolean = false,
    val showRecognizedText: Boolean = false,
) {
    val canPageBackward: Boolean get() = pageIndex > 0
    val canPageForward: Boolean get() = document != null && pageIndex < document.pageCount - 1
}

/**
 * One document, full screen.
 *
 * PDF pages are rendered one at a time, at a bounded width, and the previous bitmap is dropped
 * as the next one arrives: a 40 page PDF in a `LazyColumn` of bitmaps is how an app runs out of
 * memory on a phone. Images are handed to Coil by the viewer, which does its own sampling.
 */
@HiltViewModel
class DocumentViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val documentStore: DocumentStore,
) : ViewModel() {

    private val route: DocumentViewerRoute = savedStateHandle.toRoute()
    private val documentId: Long = route.documentId

    private val _uiState = MutableStateFlow(DocumentViewerUiState())
    val uiState: StateFlow<DocumentViewerUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null

    init {
        viewModelScope.launch {
            val document = documentRepository.getDocument(documentId)
            if (document == null) {
                _uiState.value = DocumentViewerUiState(isLoading = false, isMissing = true)
                return@launch
            }
            val itemName = runCatching {
                documentRepository.observeDocument(documentId).first()?.itemName
            }.getOrNull().orEmpty()

            _uiState.value = DocumentViewerUiState(
                isLoading = false,
                document = ViewerDocument(
                    id = document.id,
                    type = document.type,
                    mimeType = document.mimeType,
                    filePath = document.filePath,
                    itemId = document.itemId,
                    itemName = itemName,
                    storeName = document.storeName,
                    documentDate = document.documentDate,
                    addedAt = document.addedAt,
                    totalMinor = document.totalMinor,
                    currencyCode = document.currencyCode,
                    pageCount = document.pageCount.coerceAtLeast(1),
                    source = document.source,
                    sizeBytes = document.sizeBytes,
                    recognizedText = document.recognizedText,
                ),
                pageIndex = 0,
            )
            renderPage(0)
        }
    }

    private fun renderPage(index: Int) {
        val document = _uiState.value.document ?: return
        if (!document.isPdf) return

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRendering = true, pageIndex = index)
            val bitmap = documentStore.renderPage(document.filePath, index, VIEWER_WIDTH)
            _uiState.value = _uiState.value.copy(
                isRendering = false,
                pageBitmap = bitmap?.asImageBitmap(),
            )
        }
    }

    fun nextPage() {
        val state = _uiState.value
        if (!state.canPageForward) return
        renderPage(state.pageIndex + 1)
    }

    fun previousPage() {
        val state = _uiState.value
        if (!state.canPageBackward) return
        renderPage(state.pageIndex - 1)
    }

    fun showRecognizedText() {
        _uiState.value = _uiState.value.copy(showRecognizedText = true)
    }

    fun dismissRecognizedText() {
        _uiState.value = _uiState.value.copy(showRecognizedText = false)
    }

    fun requestDelete() {
        _uiState.value = _uiState.value.copy(showDeleteDialog = true)
    }

    fun dismissDelete() {
        _uiState.value = _uiState.value.copy(showDeleteDialog = false)
    }

    fun confirmDelete() {
        val state = _uiState.value
        val document = state.document ?: return
        _uiState.value = state.copy(showDeleteDialog = false, isDeleting = true)
        viewModelScope.launch {
            runCatching { documentRepository.deleteDocument(document.id) }
            _uiState.value = _uiState.value.copy(isDeleting = false, deleted = true)
        }
    }

    private companion object {
        /** Wide enough to read a receipt, narrow enough to stay in memory on a cheap phone. */
        const val VIEWER_WIDTH = 1440
    }
}
