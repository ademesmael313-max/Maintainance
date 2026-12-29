package com.upkeep.app.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.ui.theme.UpkeepSpacing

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
                name = stringResource(template.nameRes),
                roomName = stringResource(template.roomNameRes),
                roomIcon = template.roomIcon,
                category = template.category,
            )
        }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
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
                    selected = template.id in uiState.selectedIds,
                    onToggle = { viewModel.toggle(template.id) },
                )
            }
        }

        OnboardingActions(
            selectedCount = drafts.size,
            isSaving = uiState.isSaving,
            onContinue = { viewModel.complete(drafts) },
            onSkip = viewModel::skip,
        )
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
            Text(
                text = stringResource(template.detailRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingActions(
    selectedCount: Int,
    isSaving: Boolean,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UpkeepSpacing.xl, vertical = UpkeepSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
    ) {
        Text(
            text = stringResource(R.string.onboarding_selected, selectedCount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = UpkeepSpacing.sm),
        )
        Button(
            onClick = onContinue,
            enabled = selectedCount > 0 && !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(UpkeepSpacing.touchTarget),
        ) {
            Text(text = stringResource(R.string.action_continue))
        }
        TextButton(
            onClick = onSkip,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.action_skip))
        }
    }
}
