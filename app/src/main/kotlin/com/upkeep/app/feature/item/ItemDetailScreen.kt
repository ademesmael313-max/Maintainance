package com.upkeep.app.feature.item

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.daysUntil
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.UpkeepSectionCard
import com.upkeep.app.core.design.component.UpkeepTextField
import com.upkeep.app.core.design.component.intervalSummary
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.formatMoney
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
    modifier: Modifier = Modifier,
    viewModel: ItemDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val completionTarget by viewModel.completionTarget.collectAsStateWithLifecycle()
    val showDeleteDialog by viewModel.showDeleteDialog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val undoLabel = stringResource(R.string.action_undo)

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
        modifier = modifier,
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
                modifier = contentModifier,
            )
        }
    }

    val target = completionTarget
    if (target != null) {
        val currency = (uiState as? ItemDetailUiState.Content)?.content?.currencyCode ?: "USD"
        CompleteTaskDialog(
            task = target,
            currencyCode = currency,
            onConfirm = { cost, who -> viewModel.confirmComplete(cost, who) },
            onDismiss = viewModel::dismissComplete,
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
    modifier: Modifier = Modifier,
) {
    val item = content.item

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
    ) {
        PhotoImage(
            path = item.photoPath,
            contentDescription = stringResource(R.string.cd_item_photo, item.name),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 260.dp),
            shape = MaterialTheme.shapes.large,
            iconSize = 48.dp,
        )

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

        WarrantyCard(endDate = item.warrantyEndDate)

        UpkeepSectionCard(title = stringResource(R.string.item_detail_total_spent)) {
            Text(
                text = if (content.totalSpentMinor > 0L) {
                    formatMoney(content.totalSpentMinor, content.currencyCode)
                } else {
                    stringResource(R.string.item_detail_total_none)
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

@Composable
private fun WarrantyCard(endDate: LocalDate?) {
    val ended = endDate != null && daysUntil(endDate) < 0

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
            Icon(
                imageVector = UpkeepIcons.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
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
private fun dueLabel(date: LocalDate): String {
    val days = daysUntil(date)
    return when {
        days < 0L -> pluralStringResource(R.plurals.task_overdue, (-days).toInt(), (-days).toInt())
        days == 0L -> stringResource(R.string.task_due_today)
        days <= 30L -> pluralStringResource(R.plurals.task_due_in_days, days.toInt(), days.toInt())
        else -> stringResource(R.string.task_due_on, formatDate(date))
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
                    text = dueLabel(task.nextDueDate),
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

/** Optional cost and who did it; both can be left blank for a two-tap completion. */
@Composable
private fun CompleteTaskDialog(
    task: TaskEntity,
    currencyCode: String,
    onConfirm: (costText: String, performedBy: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var cost by remember { mutableStateOf("") }
    var performedBy by remember { mutableStateOf("") }
    var costInvalid by remember { mutableStateOf(false) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.task_complete_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md)) {
                Text(text = task.title, style = MaterialTheme.typography.bodyLarge)
                UpkeepTextField(
                    value = cost,
                    onValueChange = {
                        cost = it
                        costInvalid = false
                    },
                    label = stringResource(R.string.task_complete_cost),
                    isError = costInvalid,
                    errorText = stringResource(R.string.item_price_invalid),
                    keyboardType = KeyboardType.Decimal,
                )
                UpkeepTextField(
                    value = performedBy,
                    onValueChange = { performedBy = it },
                    label = stringResource(R.string.task_complete_by),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = cost.trim()
                    if (trimmed.isNotEmpty() && parseMoneyToMinor(trimmed, currencyCode) == null) {
                        costInvalid = true
                    } else {
                        onConfirm(cost, performedBy)
                    }
                },
            ) {
                Text(text = stringResource(R.string.task_complete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}
