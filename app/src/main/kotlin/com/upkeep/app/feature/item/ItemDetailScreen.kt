package com.upkeep.app.feature.item

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.daysUntil
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.ProgressRing
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.UpkeepSectionCard
import com.upkeep.app.core.design.component.dueDateLabel
import com.upkeep.app.core.design.component.intervalSummary
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.motion.predictiveBackEffect
import com.upkeep.app.core.design.motion.rememberPredictiveBackProgress
import com.upkeep.app.core.design.motion.sharedItemBounds
import com.upkeep.app.core.design.motion.sharedItemPhoto
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.formatMoney
import com.upkeep.app.core.model.warranty.WarrantyLapse
import com.upkeep.app.feature.completion.CompletionSheet
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.collect

/**
 * Everything known about one thing: what it is, how long the warranty runs, what is due,
 * what has been done and what it has cost.
 */
@Composable
fun ItemDetailScreen(
    onBack: () -> Unit,
    onEditItem: (Long) -> Unit,
    onAddTask: (Long) -> Unit,
    onEditTask: (Long) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onAddDocument: (Long) -> Unit,
    onOpenBreakMode: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ItemDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val completionTarget by viewModel.completionTarget.collectAsStateWithLifecycle()
    val showDeleteDialog by viewModel.showDeleteDialog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val undoLabel = stringResource(R.string.action_undo)

    // Back that follows the finger. Reduced motion returns 0 and the screen stays still;
    // ordinary back still arrives through the same callback.
    val backProgress = rememberPredictiveBackProgress(enabled = true, onBack = onBack)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ItemDetailEvent.Completed -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.task_completed_next,
                            formatDate(event.completion.nextDueDate),
                        ),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undo(event.completion)
                    }
                }

                ItemDetailEvent.CompletionFailed -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.task_complete_failed),
                    )
                }

                ItemDetailEvent.Undone -> Unit

                ItemDetailEvent.Deleted -> onBack()

                ItemDetailEvent.DeleteFailed -> {
                    snackbarHostState.showSnackbar(context.getString(R.string.error_message))
                }
            }
        }
    }

    UpkeepScreenScaffold(
        title = (uiState as? ItemDetailUiState.Content)?.content?.item?.name
            ?: stringResource(R.string.item_detail_title),
        onBack = onBack,
        modifier = modifier.predictiveBackEffect(backProgress),
        actions = {
            val content = (uiState as? ItemDetailUiState.Content)?.content
            if (content != null) {
                IconButton(onClick = { onEditItem(content.item.id) }) {
                    Icon(
                        imageVector = UpkeepIcons.Edit,
                        contentDescription = stringResource(R.string.action_edit),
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
        val contentModifier = Modifier.padding(innerPadding)

        when (val state = uiState) {
            ItemDetailUiState.Loading -> UpkeepLoadingState(modifier = contentModifier)

            ItemDetailUiState.NotFound -> UpkeepEmptyState(
                icon = UpkeepIcons.Item,
                title = stringResource(R.string.item_detail_not_found_title),
                message = stringResource(R.string.item_detail_not_found_message),
                modifier = contentModifier,
            )

            ItemDetailUiState.Error -> UpkeepErrorState(modifier = contentModifier)

            is ItemDetailUiState.Content -> ItemDetailBody(
                content = state.content,
                onAddTask = { onAddTask(state.content.item.id) },
                onEditTask = onEditTask,
                onCompleteTask = viewModel::requestComplete,
                onOpenDocument = onOpenDocument,
                onAddDocument = { onAddDocument(state.content.item.id) },
                onOpenBreakMode = { onOpenBreakMode(state.content.item.id) },
                modifier = contentModifier,
            )
        }
    }

    val target = completionTarget
    if (target != null) {
        val content = (uiState as? ItemDetailUiState.Content)?.content
        CompletionSheet(
            title = target.title,
            subtitle = content?.item?.name,
            currencyCode = content?.currencyCode ?: "USD",
            onDismiss = viewModel::dismissComplete,
            onConfirm = viewModel::confirmComplete,
        )
    }

    if (showDeleteDialog) {
        UpkeepConfirmDialog(
            title = stringResource(R.string.item_delete_title),
            message = stringResource(R.string.item_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
}

@Composable
private fun ItemDetailBody(
    content: ItemDetailContent,
    onAddTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    onCompleteTask: (TaskEntity) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onAddDocument: () -> Unit,
    onOpenBreakMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = content.item
    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
    ) {
        ItemHero(item = item, scroll = scroll)

        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
            Text(text = item.name, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = listOfNotNull(
                    stringResource(item.category.labelRes()),
                    content.roomName?.let { room -> stringResource(R.string.item_detail_room, room) },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        WarrantyCard(item = item)

        BreakModeCard(onClick = onOpenBreakMode)

        UpkeepSectionCard(title = stringResource(R.string.item_detail_total_spent)) {
            Text(
                text = if (content.spent.isEmpty()) {
                    stringResource(R.string.item_detail_total_none)
                } else {
                    // One line per currency: two currencies are never added together.
                    content.spent.joinToString(separator = "\n") { total ->
                        formatMoney(total.amountMinor, total.currencyCode)
                    }
                },
                style = MaterialTheme.typography.headlineMedium,
            )
            DetailRow(labelRes = R.string.item_label_brand, value = item.brand)
            DetailRow(labelRes = R.string.item_label_model, value = item.model)
            DetailRow(labelRes = R.string.item_label_serial, value = item.serialNumber)
            DetailRow(
                labelRes = R.string.item_label_purchased,
                value = item.purchaseDate?.let(::formatDate),
            )
            DetailRow(
                labelRes = R.string.item_label_price,
                value = item.priceMinor?.let { minor -> formatMoney(minor, content.currencyCode) },
            )
            DetailRow(labelRes = R.string.item_field_notes, value = item.notes)
        }

        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
            SectionHeader(text = stringResource(R.string.item_detail_tasks_title))

            if (content.tasks.isEmpty()) {
                Text(
                    text = stringResource(R.string.item_detail_tasks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        content.tasks.forEachIndexed { index, task ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            TaskRow(
                                task = task,
                                onClick = { onEditTask(task.id) },
                                onComplete = { onCompleteTask(task) },
                            )
                        }
                    }
                }
            }

            TextButton(onClick = onAddTask) {
                Text(text = stringResource(R.string.item_detail_add_task))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
            SectionHeader(text = stringResource(R.string.item_documents_title))

            if (content.documents.isEmpty()) {
                Text(
                    text = stringResource(R.string.item_documents_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // A scan that lands while this screen is open falls into the stack once. Keyed
                // on the newest id, so re-reading the list cannot replay the drop.
                val newestId = content.documents.firstOrNull()?.document?.id
                val reduceMotion = LocalReduceMotion.current
                val drop = remember(newestId) { Animatable(0f) }
                var previousTopId by rememberSaveable { mutableStateOf(0L) }
                LaunchedEffect(newestId) {
                    val previous = previousTopId
                    previousTopId = newestId ?: 0L
                    if (!reduceMotion && previous != 0L && newestId != null && newestId != previous) {
                        drop.snapTo(-28f)
                        drop.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.55f,
                                stiffness = Spring.StiffnessLow,
                            ),
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md)) {
                    items(items = content.documents, key = { row -> row.document.id }) { row ->
                        val isNewest = row.document.id == newestId
                        DocumentThumb(
                            document = row,
                            onClick = { onOpenDocument(row.document.id) },
                            modifier = Modifier
                                // Adds and removes close the gap instead of jumping.
                                .animateItem()
                                .graphicsLayer {
                                    if (isNewest) translationY = drop.value.dp.toPx()
                                },
                        )
                    }
                }
            }

            TextButton(onClick = onAddDocument) {
                Text(text = stringResource(R.string.item_documents_add))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
            SectionHeader(text = stringResource(R.string.item_detail_history_title))

            if (content.logs.isEmpty()) {
                Text(
                    text = stringResource(R.string.item_detail_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        content.logs.forEachIndexed { index, log ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            HistoryRow(log = log, currencyCode = content.currencyCode)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The detail hero: a fixed, clipped frame with the photo oversized inside it.
 *
 * Parallax is a translation of the photo *inside* its frame, never a change to the frame itself.
 * The photo is 280 dp tall in a 220 dp window, which leaves 30 dp of slack on each side — more
 * than the 28 dp the parallax can travel — so no edge can ever be revealed no matter where the
 * scroll stops. That is also why scrolling does not touch layout: the page moves, the frame does
 * not, and there is nothing to relayout per frame.
 */
/**
 * The way into break mode, where a worried person will find it: directly under the warranty,
 * phrased as the problem rather than as a feature.
 */
@Composable
private fun BreakModeCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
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
                imageVector = UpkeepIcons.Alert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.break_mode_open),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.break_mode_open_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = UpkeepIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ItemHero(item: ItemEntity, scroll: ScrollState) {
    val reduceMotion = LocalReduceMotion.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .sharedItemBounds(key = "item-card-${item.id}")
            .clip(MaterialTheme.shapes.large),
    ) {
        PhotoImage(
            path = item.photoPath,
            contentDescription = stringResource(R.string.cd_item_photo, item.name),
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.Center)
                .graphicsLayer {
                    if (!reduceMotion) {
                        translationY = (scroll.value * 0.12f).coerceIn(0f, 28f)
                        val zoom = 1f + (scroll.value.toFloat() / 2400f).coerceIn(0f, 0.08f)
                        scaleX = zoom
                        scaleY = zoom
                    }
                }
                .sharedItemPhoto(key = "item-photo-${item.id}"),
            shape = MaterialTheme.shapes.large,
            iconSize = 48.dp,
        )
    }
}

@Composable
private fun WarrantyCard(item: ItemEntity) {
    val endDate = item.warrantyEndDate
    val ended = endDate != null && daysUntil(endDate) < 0
    val remaining = WarrantyLapse.remainingFraction(
        purchased = item.purchaseDate,
        ends = endDate,
        today = LocalDate.now(),
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (ended) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Fills once, the first time the screen is opened: the warranty's own story in one
            // 900 ms move, then a truthful gauge that only moves when the number does.
            // A warranty with no dates gets the plain shield instead of an empty ring, because
            // an empty ring means "ran out" and that would be a lie.
            if (remaining == null) {
                Icon(
                    imageVector = UpkeepIcons.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            } else {
                ProgressRing(
                    progress = remaining,
                    animateOneTime = true,
                    size = 56.dp,
                    strokeWidth = 5.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
                    content = {
                        Icon(
                            imageVector = UpkeepIcons.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
                Text(
                    text = stringResource(R.string.item_detail_warranty_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = warrantyHeadline(endDate),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (endDate != null && !ended) {
                    Text(
                        text = stringResource(R.string.warranty_until, formatDate(endDate)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun warrantyHeadline(endDate: LocalDate?): String {
    if (endDate == null) return stringResource(R.string.warranty_none)
    val days = daysUntil(endDate)
    return when {
        days < 0L -> stringResource(R.string.warranty_ended_on, formatDate(endDate))
        days == 0L -> stringResource(R.string.warranty_ends_today)
        else -> pluralStringResource(R.plurals.warranty_days_left, days.toInt(), days.toInt())
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onClick: () -> Unit,
    onComplete: () -> Unit,
) {
    val overdue = daysUntil(task.nextDueDate) < 0L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = task.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = intervalSummary(task.intervalValue, task.intervalUnit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (overdue) {
                    Icon(
                        imageVector = UpkeepIcons.Alert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = dueDateLabel(task.nextDueDate),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (overdue) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        IconButton(onClick = onComplete) {
            Icon(
                imageVector = UpkeepIcons.Check,
                contentDescription = stringResource(R.string.cd_mark_done, task.title),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun HistoryRow(log: ServiceLogEntity, currencyCode: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatDate(log.dateDone),
                style = MaterialTheme.typography.bodyLarge,
            )
            val details = listOfNotNull(
                log.performedBy?.takeIf { it.isNotBlank() },
                log.note?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        log.costMinor?.let { minor ->
            Text(
                text = formatMoney(minor, log.currencyCode ?: currencyCode),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        if (log.photoPath != null) {
            PhotoImage(
                path = log.photoPath,
                contentDescription = stringResource(
                    R.string.cd_completion_photo,
                    formatDate(log.dateDone),
                ),
                modifier = Modifier.size(56.dp),
                shape = MaterialTheme.shapes.small,
                iconSize = 20.dp,
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = UpkeepSpacing.sm),
    )
}

@Composable
private fun DetailRow(labelRes: Int, value: String?) {
    if (!value.isNullOrBlank()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = UpkeepSpacing.md),
            )
        }
    }
}

/** A document as it appears on a thing: its first page, its store and its kind. */
@Composable
private fun DocumentThumb(
    document: com.upkeep.app.core.database.dao.DocumentWithItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val row = document.document
    val title = row.storeName?.takeIf { name -> name.isNotBlank() }
        ?: stringResource(row.type.labelRes())

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier.width(132.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                val thumbnail = row.thumbnailPath
                if (thumbnail != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(File(thumbnail))
                            .crossfade(true)
                            .build(),
                        contentDescription = stringResource(R.string.cd_vault_thumbnail, title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (row.mimeType == "application/pdf") {
                            UpkeepIcons.File
                        } else {
                            UpkeepIcons.Photo
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(UpkeepSpacing.sm),
            )
        }
    }
}
