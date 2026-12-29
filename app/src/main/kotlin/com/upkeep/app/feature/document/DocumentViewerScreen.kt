package com.upkeep.app.feature.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.motion.predictiveBackEffect
import com.upkeep.app.core.design.motion.rememberPredictiveBackProgress
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.formatMoney
import java.io.File

/**
 * One document, as large as the screen allows and as close as a pinch asks for.
 *
 * Images are drawn straight from the file; PDF pages are rendered one at a time by the view
 * model, so a long PDF costs one bitmap rather than one per page.
 */
@Composable
fun DocumentViewerScreen(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DocumentViewerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val deletedMessage = stringResource(R.string.viewer_deleted)

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) {
            snackbarHostState.showSnackbar(deletedMessage)
            onBack()
        }
    }

    // The viewer is the screen a back gesture is most likely to interrupt, so it is the one
    // that follows the finger: it shrinks and rounds while the gesture is live, settles back if
    // the gesture is abandoned, and leaves from wherever it was if it commits.
    val backProgress = rememberPredictiveBackProgress(enabled = true, onBack = onBack)

    val document = uiState.document
    val title = document?.storeName?.takeIf { it.isNotBlank() }
        ?: document?.let { viewer -> stringResource(viewer.type.labelRes()) }
        ?: stringResource(R.string.vault_document_untitled)

    UpkeepScreenScaffold(
        title = title,
        onBack = onBack,
        modifier = modifier.predictiveBackEffect(backProgress),
        actions = {
            if (document != null) {
                IconButton(onClick = viewModel::showRecognizedText) {
                    Icon(
                        imageVector = UpkeepIcons.File,
                        contentDescription = stringResource(R.string.viewer_text_action),
                    )
                }
                IconButton(onClick = viewModel::requestDelete) {
                    Icon(
                        imageVector = UpkeepIcons.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                    )
                }
            }
        },
    ) { innerPadding ->
        // A local val, so the null check below is a smart cast the compiler can follow.
        val current = uiState.document
        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = Modifier.padding(innerPadding))

            current == null -> UpkeepErrorState(
                modifier = Modifier.padding(innerPadding),
                message = stringResource(R.string.viewer_missing),
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                ZoomableDocument(
                    document = current,
                    pageBitmap = uiState.pageBitmap,
                    isRendering = uiState.isRendering,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                ViewerFooter(
                    document = current,
                    pageIndex = uiState.pageIndex,
                    canPageBackward = uiState.canPageBackward,
                    canPageForward = uiState.canPageForward,
                    onPrevious = viewModel::previousPage,
                    onNext = viewModel::nextPage,
                    onOpenItem = { onOpenItem(current.itemId) },
                )
            }
        }
    }

    if (uiState.showDeleteDialog) {
        UpkeepConfirmDialog(
            title = stringResource(R.string.viewer_delete_title),
            message = stringResource(R.string.viewer_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }

    if (uiState.showRecognizedText) {
        RecognisedTextDialog(
            text = document?.recognizedText,
            onDismiss = viewModel::dismissRecognizedText,
        )
    }
}

@Composable
private fun ZoomableDocument(
    document: ViewerDocument,
    pageBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    isRendering: Boolean,
    modifier: Modifier = Modifier,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    offset = if (scale > 1f) offset + pan else Offset.Zero
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else DOUBLE_TAP_ZOOM
                        if (scale == 1f) offset = Offset.Zero
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val zoomModifier = Modifier
            .fillMaxSize()
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
            )

        if (document.isPdf) {
            if (pageBitmap != null) {
                Image(
                    bitmap = pageBitmap,
                    contentDescription = stringResource(R.string.cd_document_preview),
                    contentScale = ContentScale.Fit,
                    modifier = zoomModifier,
                )
            }
            if (isRendering || pageBitmap == null) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(File(document.filePath))
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(R.string.cd_document_preview),
                contentScale = ContentScale.Fit,
                modifier = zoomModifier,
            )
        }

        if (scale <= 1f) {
            Text(
                text = stringResource(R.string.viewer_zoom_hint),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = UpkeepSpacing.sm),
            )
        }
    }
}

@Composable
private fun ViewerFooter(
    document: ViewerDocument,
    pageIndex: Int,
    canPageBackward: Boolean,
    canPageForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenItem: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    TextButton(
                        onClick = onOpenItem,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.viewer_open_item, document.itemName),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val details = listOfNotNull(
                        document.documentDate?.let(::formatDate) ?: formatDate(document.addedAt),
                        document.totalMinor?.let { total ->
                            formatMoney(total, document.currencyCode ?: "USD")
                        },
                        stringResource(document.type.labelRes()),
                        stringResource(
                            when (document.source) {
                                DocumentSource.SCANNER -> R.string.viewer_source_scanner
                                DocumentSource.PHOTO -> R.string.viewer_source_photo
                                DocumentSource.FILE -> R.string.viewer_source_file
                            },
                        ),
                    ).joinToString(" · ")
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (document.hasMultiplePages) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPrevious, enabled = canPageBackward) {
                            Icon(
                                imageVector = UpkeepIcons.ChevronLeft,
                                contentDescription = stringResource(R.string.viewer_previous_page),
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.viewer_page_of,
                                pageIndex + 1,
                                document.pageCount,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        IconButton(onClick = onNext, enabled = canPageForward) {
                            Icon(
                                imageVector = UpkeepIcons.ChevronRight,
                                contentDescription = stringResource(R.string.viewer_next_page),
                            )
                        }
                    }
                }
            }

            if (document.sizeBytes > 0L) {
                val sizeMb = (document.sizeBytes / (1024 * 1024)).coerceAtLeast(1).toInt()
                Text(
                    text = pluralStringResource(R.plurals.vault_size_mb, sizeMb, sizeMb),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecognisedTextDialog(text: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.viewer_text_title)) },
        text = {
            if (text.isNullOrBlank()) {
                Text(text = stringResource(R.string.viewer_text_empty))
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_done))
            }
        },
    )
}

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 6f
private const val DOUBLE_TAP_ZOOM = 2.5f
