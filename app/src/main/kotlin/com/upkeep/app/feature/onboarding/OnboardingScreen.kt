package com.upkeep.app.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepIntervalInput
import com.upkeep.app.core.design.component.UpkeepTextField
import com.upkeep.app.core.design.component.intervalSummary
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.Interval

/**
 * Two steps. First pick what you own; then look at the reminders Upkeep proposes and change
 * any of them. Nothing is written until the last button is pressed.
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val templates = ApplianceTemplates.all

    // Resolved here, in composition, so all user-facing text stays in string resources.
    val drafts = templates
        .filter { template -> template.id in uiState.selectedIds }
        .map { template ->
            OnboardingDraft(
                templateId = template.id,
                name = stringResource(template.nameRes),
                roomName = stringResource(template.roomNameRes),
                roomIcon = template.roomIcon,
                category = template.category,
                taskTitle = uiState.taskTitles[template.id]
                    ?: stringResource(template.taskTitleRes),
                interval = template.intervalOrDefault(uiState),
            )
        }

    var editing by remember { mutableStateOf<OnboardingDraft?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        when (uiState.step) {
            OnboardingStep.PICK -> PickStep(
                templates = templates,
                selectedIds = uiState.selectedIds,
                onToggle = viewModel::toggle,
                onContinue = viewModel::showReview,
                onSkip = viewModel::skip,
            )

            OnboardingStep.REVIEW -> ReviewStep(
                drafts = drafts,
                isSaving = uiState.isSaving,
                saveFailed = uiState.saveFailed,
                onEdit = { draft -> editing = draft },
                onAdd = { viewModel.complete(drafts) },
                onBack = viewModel::backToPick,
            )
        }
    }

    editing?.let { draft ->
        EditSuggestedTaskDialog(
            draft = draft,
            onDismiss = { editing = null },
            onConfirm = { title, interval ->
                viewModel.updateTask(draft.templateId, title, interval)
                editing = null
            },
        )
    }
}

@Composable
private fun ColumnScope.PickStep(
    templates: List<ApplianceTemplate>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(
            start = UpkeepSpacing.xl,
            top = UpkeepSpacing.xxl,
            end = UpkeepSpacing.xl,
            bottom = UpkeepSpacing.lg,
        ),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            OnboardingHeader()
        }

        items(items = templates, key = { template -> template.id }) { template ->
            TemplateCard(
                template = template,
                selected = template.id in selectedIds,
                onToggle = { onToggle(template.id) },
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UpkeepSpacing.xl, vertical = UpkeepSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
    ) {
        Text(
            text = stringResource(R.string.onboarding_selected, selectedIds.size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = UpkeepSpacing.sm),
        )
        Button(
            onClick = onContinue,
            enabled = selectedIds.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(text = stringResource(R.string.action_continue))
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.action_skip))
        }
    }
}

@Composable
private fun OnboardingHeader() {
    Column(modifier = Modifier.padding(bottom = UpkeepSpacing.md)) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(UpkeepSpacing.md))
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.displaySmall,
        )
        Spacer(modifier = Modifier.height(UpkeepSpacing.sm))
        Text(
            text = stringResource(R.string.onboarding_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TemplateCard(
    template: ApplianceTemplate,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "templateCardContainer",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(modifier = Modifier.padding(UpkeepSpacing.lg)) {
            Text(
                text = stringResource(template.nameRes),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(UpkeepSpacing.xs))
            // Built from the real interval and room, so the card cannot drift from the data.
            Text(
                text = listOf(
                    intervalSummary(template.interval.value, template.interval.unit),
                    stringResource(template.roomNameRes),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ColumnScope.ReviewStep(
    drafts: List<OnboardingDraft>,
    isSaving: Boolean,
    saveFailed: Boolean,
    onEdit: (OnboardingDraft) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(
            start = UpkeepSpacing.xl,
            top = UpkeepSpacing.xxl,
            end = UpkeepSpacing.xl,
            bottom = UpkeepSpacing.lg,
        ),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = UpkeepSpacing.sm)) {
                Text(
                    text = stringResource(R.string.onboarding_review_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(modifier = Modifier.height(UpkeepSpacing.sm))
                Text(
                    text = stringResource(R.string.onboarding_review_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(items = drafts, key = { draft -> draft.templateId }) { draft ->
            ReviewRow(draft = draft, onClick = { onEdit(draft) })
        }

        item {
            Text(
                text = stringResource(R.string.onboarding_suggestion_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = UpkeepSpacing.sm),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UpkeepSpacing.xl, vertical = UpkeepSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
    ) {
        if (saveFailed) {
            Text(
                text = stringResource(R.string.save_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = UpkeepSpacing.sm),
            )
        }
        Button(
            onClick = onAdd,
            enabled = drafts.isNotEmpty() && !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(
                text = if (drafts.size == 1) {
                    stringResource(R.string.onboarding_add_one)
                } else {
                    stringResource(R.string.onboarding_add_things, drafts.size)
                },
            )
        }
        TextButton(
            onClick = onBack,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.onboarding_back_to_picks))
        }
    }
}

@Composable
private fun ReviewRow(
    draft: OnboardingDraft,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = draft.name, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(UpkeepSpacing.xs))
                Text(
                    text = stringResource(
                        R.string.onboarding_task_row,
                        draft.taskTitle,
                        intervalSummary(draft.interval.value, draft.interval.unit),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.onboarding_change_interval),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun EditSuggestedTaskDialog(
    draft: OnboardingDraft,
    onDismiss: () -> Unit,
    onConfirm: (title: String, interval: Interval) -> Unit,
) {
    var title by remember(draft) { mutableStateOf(draft.taskTitle) }
    var value by remember(draft) { mutableStateOf(draft.interval.value.toString()) }
    var unit by remember(draft) { mutableStateOf(draft.interval.unit) }
    var invalid by remember(draft) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = draft.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md)) {
                UpkeepTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = stringResource(R.string.task_title_label),
                )
                UpkeepIntervalInput(
                    value = value,
                    onValueChange = {
                        value = it
                        invalid = false
                    },
                    unit = unit,
                    onUnitChange = { unit = it },
                    isError = invalid,
                    errorText = stringResource(R.string.task_interval_invalid),
                )
                Text(
                    text = stringResource(R.string.task_suggestion_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = value.trim().toIntOrNull()
                    if (title.isBlank() || parsed == null || parsed < 1) {
                        invalid = true
                    } else {
                        onConfirm(
                            title.trim(),
                            Interval(value = parsed.coerceAtMost(999), unit = unit),
                        )
                    }
                },
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}
