package com.upkeep.app.feature.document

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.upkeep.app.R
import com.upkeep.app.core.common.currencyLabel
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.data.DocumentScanner
import com.upkeep.app.core.data.DocumentStore
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepDateField
import com.upkeep.app.core.design.component.UpkeepDatePickerDialog
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.UpkeepTextField
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.document.DocumentMeta
import com.upkeep.app.core.model.formatMoney
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Adding or editing a document: pick a source, copy it, look at it, and fill in what it says.
 *
 * The three sources are peers, not a hierarchy: the ML Kit scanner is the nicest when Google
 * Play services is there, and the photo and file pickers do the same job when it is not. Every
 * suggestion from the recogniser is shown with a *Use* button and nothing is applied on its own.
 */
@Composable
fun DocumentEditorScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DocumentEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failureMessage = stringResource(R.string.document_save_failed)

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showScannerUnavailable by rememberSaveable { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> viewModel.onPicked(uri, DocumentSource.PHOTO) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> viewModel.onPicked(uri, DocumentSource.FILE) }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val scan = DocumentScanner.parseResult(result.resultCode, result.data)
        // A cancelled scan returns null and therefore copies nothing: no temp files to sweep.
        viewModel.onPicked(
            uri = scan?.uri,
            source = DocumentSource.SCANNER,
            reportedMimeType = scan?.mimeType,
        )
    }

    val scannerSupported = remember { DocumentScanner.isSupported() }
    val launchScanner: () -> Unit = {
        val activity = context.findActivity()
        if (activity == null || !scannerSupported) {
            showScannerUnavailable = true
        } else {
            scope.launch {
                val sender = withContext(Dispatchers.IO) {
                    DocumentScanner.startIntentSender(activity)
                }
                if (sender == null) {
                    showScannerUnavailable = true
                } else {
                    scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorEvent.Saved -> onSaved(event.documentId)
                EditorEvent.Failed -> snackbarHostState.showSnackbar(failureMessage)
            }
        }
    }

    val hasUnsavedFile = uiState.isNew && uiState.hasFile
    val requestBack: () -> Unit = {
        if (hasUnsavedFile) showDiscardDialog = true else onBack()
    }
    BackHandler(enabled = hasUnsavedFile, onBack = requestBack)

    UpkeepScreenScaffold(
        title = stringResource(
            if (uiState.isNew) {
                R.string.document_editor_new_title
            } else {
                R.string.document_editor_edit_title
            },
        ),
        onBack = requestBack,
        modifier = modifier,
    ) { innerPadding ->
        if (uiState.isLoading) {
            UpkeepLoadingState(modifier = Modifier.padding(innerPadding))
            return@UpkeepScreenScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
        ) {
            SourceSection(
                uiState = uiState,
                scannerSupported = scannerSupported,
                onScan = launchScanner,
                onPhoto = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onFile = { filePicker.launch(arrayOf("image/*", "application/pdf")) },
            )

            uiState.copyFailure?.let { failure -> CopyFailureCard(failure = failure) }

            if (uiState.isCopying) {
                Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.document_copying),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            uiState.filePath?.let { path ->
                DocumentPreview(
                    path = uiState.thumbnailPath ?: path,
                    mimeType = uiState.mimeType,
                    title = uiState.storeName.ifBlank { stringResource(R.string.vault_document_untitled) },
                )
                val sizeMb = (uiState.sizeBytes / (1024 * 1024)).coerceAtLeast(1).toInt()
                Text(
                    text = pluralStringResource(
                        R.plurals.vault_pages,
                        uiState.pageCount,
                        uiState.pageCount,
                    ) + " · " + pluralStringResource(R.plurals.vault_size_mb, sizeMb, sizeMb),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (uiState.hasFile) {
                RecognitionSection(uiState = uiState)
                SuggestionsSection(
                    uiState = uiState,
                    onUseStore = viewModel::useStoreSuggestion,
                    onUseDate = viewModel::useDateSuggestion,
                    onUseTotal = viewModel::useTotalSuggestion,
                )
            }

            DetailsSection(
                uiState = uiState,
                onItem = viewModel::setItem,
                onType = viewModel::setType,
                onStore = viewModel::setStoreName,
                onTotal = viewModel::setTotalText,
                onPickDate = { showDatePicker = true },
            )

            uiState.fieldError?.let { error ->
                Text(
                    text = stringResource(
                        when (error) {
                            EditorFieldError.NO_ITEM -> R.string.document_error_no_item
                            EditorFieldError.BAD_TOTAL -> R.string.document_error_bad_total
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = viewModel::save,
                enabled = uiState.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = UpkeepSpacing.touchTarget),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(text = stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDatePicker) {
        UpkeepDatePickerDialog(
            initialDate = uiState.documentDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { date ->
                viewModel.setDate(date)
                showDatePicker = false
            },
        )
    }

    if (showDiscardDialog) {
        UpkeepConfirmDialog(
            title = stringResource(R.string.document_discard_title),
            message = stringResource(R.string.document_discard_message),
            confirmLabel = stringResource(R.string.action_discard),
            onConfirm = {
                showDiscardDialog = false
                onBack()
            },
            onDismiss = { showDiscardDialog = false },
            destructive = true,
        )
    }

    if (showScannerUnavailable) {
        UpkeepConfirmDialog(
            title = stringResource(R.string.document_source_scanner),
            message = stringResource(R.string.document_source_scanner_unavailable),
            confirmLabel = stringResource(R.string.action_done),
            onConfirm = { showScannerUnavailable = false },
            onDismiss = { showScannerUnavailable = false },
        )
    }
}

@Composable
private fun SourceSection(
    uiState: DocumentEditorUiState,
    scannerSupported: Boolean,
    onScan: () -> Unit,
    onPhoto: () -> Unit,
    onFile: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
        Text(
            text = stringResource(R.string.document_source_title),
            style = MaterialTheme.typography.titleMedium,
        )

        SourceButton(
            icon = UpkeepIcons.Scan,
            title = stringResource(R.string.document_source_scanner),
            supporting = stringResource(
                if (scannerSupported) {
                    R.string.document_source_scanner_supporting
                } else {
                    R.string.document_source_scanner_unavailable
                },
            ),
            enabled = !uiState.isCopying,
            onClick = onScan,
        )
        SourceButton(
            icon = UpkeepIcons.Photo,
            title = stringResource(R.string.document_source_photo),
            supporting = stringResource(R.string.document_source_photo_supporting),
            enabled = !uiState.isCopying,
            onClick = onPhoto,
        )
        SourceButton(
            icon = UpkeepIcons.File,
            title = stringResource(R.string.document_source_file),
            supporting = stringResource(R.string.document_source_file_supporting),
            enabled = !uiState.isCopying,
            onClick = onFile,
        )
    }
}

@Composable
private fun SourceButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    supporting: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CopyFailureCard(failure: CopyFailure) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = when (failure) {
                CopyFailure.UNSUPPORTED_TYPE -> stringResource(R.string.document_copy_unsupported)
                CopyFailure.TOO_LARGE -> stringResource(
                    R.string.document_copy_too_large,
                    DocumentStore.MAX_BYTES / (1024 * 1024),
                )
                CopyFailure.UNREADABLE -> stringResource(R.string.document_copy_unreadable)
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(UpkeepSpacing.lg),
        )
    }
}

@Composable
private fun DocumentPreview(path: String, mimeType: String?, title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 320.dp)
            .clip(MaterialTheme.shapes.large),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(File(path))
                .crossfade(true)
                .build(),
            contentDescription = stringResource(R.string.cd_document_preview),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth(),
        )
        Surface(
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(UpkeepSpacing.sm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.padding(horizontal = UpkeepSpacing.sm, vertical = 2.dp),
            )
        }
        if (DocumentMeta.isPdf(mimeType)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(UpkeepSpacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.vault_pdf_badge),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = UpkeepSpacing.sm, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun RecognitionSection(uiState: DocumentEditorUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
        when (uiState.recognition) {
            RecognitionState.RUNNING -> Row(
                horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    text = stringResource(R.string.document_recognition_running),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            RecognitionState.DONE -> Text(
                text = stringResource(R.string.document_recognition_done),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RecognitionState.EMPTY -> Text(
                text = stringResource(R.string.document_recognition_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RecognitionState.IDLE -> Unit
        }

        if (uiState.recognition != RecognitionState.IDLE) {
            // Said plainly, every time: which scripts are read, and that typing always works.
            Text(
                text = stringResource(R.string.document_recognition_scripts),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SuggestionsSection(
    uiState: DocumentEditorUiState,
    onUseStore: () -> Unit,
    onUseDate: () -> Unit,
    onUseTotal: () -> Unit,
) {
    val suggestions = uiState.suggestions
    val currency = suggestions.currencyCode ?: uiState.currencyCode
    val rows = buildList {
        suggestions.store?.let { store ->
            add(stringResource(R.string.document_suggestion_store, store) to onUseStore)
        }
        suggestions.date?.let { date ->
            add(stringResource(R.string.document_suggestion_date, formatDate(date)) to onUseDate)
        }
        suggestions.totalMinor?.let { total ->
            add(
                stringResource(
                    R.string.document_suggestion_total,
                    formatMoney(total, currency),
                ) to onUseTotal,
            )
        }
    }

    if (rows.isEmpty()) return

    // One row per suggestion, each with its own confirmation, so a wrong guess never arrives
    // attached to a right one.
    Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
        rows.forEach { suggestion ->
            SuggestionRow(message = suggestion.first, onUse = suggestion.second)
        }
    }
}

@Composable
private fun SuggestionRow(message: String, onUse: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = UpkeepSpacing.lg, end = UpkeepSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = UpkeepSpacing.md),
            )
            TextButton(onClick = onUse) {
                Text(text = stringResource(R.string.document_suggestion_use))
            }
        }
    }
}

@Composable
private fun DetailsSection(
    uiState: DocumentEditorUiState,
    onItem: (Long) -> Unit,
    onType: (DocumentType) -> Unit,
    onStore: (String) -> Unit,
    onTotal: (String) -> Unit,
    onPickDate: () -> Unit,
) {
    var itemMenuOpen by remember { mutableStateOf(false) }
    val selectedItem = uiState.items.firstOrNull { option -> option.id == uiState.itemId }

    Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md)) {
        Box {
            OutlinedFieldButton(
                label = stringResource(R.string.document_field_item),
                value = selectedItem?.name
                    ?: stringResource(R.string.document_field_item_placeholder),
                isPlaceholder = selectedItem == null,
                onClick = { itemMenuOpen = true },
            )
            DropdownMenu(expanded = itemMenuOpen, onDismissRequest = { itemMenuOpen = false }) {
                uiState.items.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text = option.name) },
                        onClick = {
                            itemMenuOpen = false
                            onItem(option.id)
                        },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
            Text(
                text = stringResource(R.string.document_field_kind),
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
                DocumentType.entries.forEach { type ->
                    FilterChip(
                        selected = uiState.type == type,
                        onClick = { onType(type) },
                        label = { Text(text = stringResource(type.labelRes())) },
                    )
                }
            }
        }

        UpkeepTextField(
            value = uiState.storeName,
            onValueChange = onStore,
            label = stringResource(R.string.document_field_store),
        )

        UpkeepDateField(
            label = stringResource(R.string.document_field_date),
            date = uiState.documentDate,
            onClick = onPickDate,
        )

        UpkeepTextField(
            value = uiState.totalText,
            onValueChange = onTotal,
            label = stringResource(R.string.document_field_total),
            supportingText = currencyLabel(uiState.currencyCode),
            keyboardType = KeyboardType.Decimal,
            isError = uiState.fieldError == EditorFieldError.BAD_TOTAL,
            errorText = stringResource(R.string.document_error_bad_total),
        )
    }
}

@Composable
private fun OutlinedFieldButton(
    label: String,
    value: String,
    isPlaceholder: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isPlaceholder) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Compose has no Activity accessor; the scanner needs one, and this is the smallest bridge. */
private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
