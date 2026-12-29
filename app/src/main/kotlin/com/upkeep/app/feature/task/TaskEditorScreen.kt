package com.upkeep.app.feature.task

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.currencyLabel
import com.upkeep.app.core.design.component.DiscardChangesDialog
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepDateField
import com.upkeep.app.core.design.component.UpkeepDatePickerDialog
import com.upkeep.app.core.design.component.UpkeepIntervalInput
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepSaveBar
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.UpkeepSectionCard
import com.upkeep.app.core.design.component.UpkeepTextField
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing

/**
 * Add or edit a task. Only the title is required; the interval defaults to every three
 * months and the first due date to three months from today, so a task can be saved in two
 * taps and refined later.
 */
@Composable
fun TaskEditorScreen(
    onBack: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val form = uiState.form

    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val attemptBack: () -> Unit = {
        if (uiState.isDirty) showDiscard = true else onBack()
    }
    BackHandler { attemptBack() }

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onFinished()
    }

    UpkeepScreenScaffold(
        title = stringResource(
            if (uiState.isNew) R.string.task_add_title else R.string.task_edit_title,
        ),
        onBack = attemptBack,
        actions = {
            if (!uiState.isNew) {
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
        val contentModifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()

        if (uiState.isLoading) {
            UpkeepLoadingState(modifier = contentModifier)
        } else {
            Column(modifier = contentModifier) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
                ) {
                    UpkeepSectionCard(title = null) {
                        UpkeepTextField(
                            value = form.title,
                            onValueChange = viewModel::updateTitle,
                            label = stringResource(R.string.task_title_label),
                            placeholder = stringResource(R.string.task_title_placeholder),
                            isError = uiState.showTitleError,
                            errorText = stringResource(R.string.task_title_required),
                        )

                        Text(
                            text = stringResource(R.string.task_item_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
                        ) {
                            FilterChip(
                                selected = form.itemId == null,
                                onClick = { viewModel.updateItem(null) },
                                label = { Text(text = stringResource(R.string.task_item_none)) },
                            )
                            uiState.items.forEach { item ->
                                FilterChip(
                                    selected = item.id == form.itemId,
                                    onClick = { viewModel.updateItem(item.id) },
                                    label = { Text(text = item.name) },
                                )
                            }
                        }
                    }

                    UpkeepSectionCard(title = stringResource(R.string.task_section_when)) {
                        UpkeepIntervalInput(
                            value = form.intervalValue,
                            onValueChange = viewModel::updateIntervalValue,
                            unit = form.intervalUnit,
                            onUnitChange = viewModel::updateIntervalUnit,
                            isError = uiState.intervalError,
                            errorText = stringResource(R.string.task_interval_invalid),
                        )

                        UpkeepDateField(
                            label = stringResource(R.string.task_next_due_label),
                            date = form.nextDueDate,
                            onClick = { showDatePicker = true },
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = form.fixedSchedule,
                                    role = Role.Switch,
                                    onValueChange = viewModel::updateFixedSchedule,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.task_fixed_schedule),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = stringResource(R.string.task_fixed_schedule_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = form.fixedSchedule,
                                onCheckedChange = null,
                            )
                        }

                        UpkeepTextField(
                            value = form.leadDays,
                            onValueChange = viewModel::updateLeadDays,
                            label = stringResource(R.string.task_reminder_lead),
                            isError = uiState.leadError,
                            errorText = stringResource(R.string.task_lead_invalid),
                            keyboardType = KeyboardType.Number,
                        )

                        Text(
                            text = stringResource(R.string.task_suggestion_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    UpkeepSectionCard(title = stringResource(R.string.task_section_cost)) {
                        UpkeepTextField(
                            value = form.estimatedCost,
                            onValueChange = viewModel::updateEstimatedCost,
                            label = stringResource(R.string.task_estimated_cost),
                            isError = uiState.costError,
                            errorText = stringResource(R.string.item_price_invalid),
                            supportingText = currencyLabel(uiState.currencyCode),
                            keyboardType = KeyboardType.Decimal,
                        )
                        UpkeepTextField(
                            value = form.partSize,
                            onValueChange = viewModel::updatePartSize,
                            label = stringResource(R.string.task_part_size),
                        )
                    }
                }

                UpkeepSaveBar(
                    enabled = form.title.isNotBlank() && !uiState.isSaving,
                    isSaving = uiState.isSaving,
                    errorText = if (uiState.saveFailed) {
                        stringResource(R.string.save_failed)
                    } else {
                        null
                    },
                    onSave = viewModel::save,
                )
            }
        }
    }

    if (showDatePicker) {
        UpkeepDatePickerDialog(
            initialDate = form.nextDueDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = viewModel::updateNextDueDate,
        )
    }

    if (showDiscard) {
        DiscardChangesDialog(
            onDiscard = {
                showDiscard = false
                onBack()
            },
            onKeepEditing = { showDiscard = false },
        )
    }

    if (uiState.showDeleteDialog) {
        UpkeepConfirmDialog(
            title = stringResource(R.string.task_delete_title),
            message = stringResource(R.string.task_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
}
