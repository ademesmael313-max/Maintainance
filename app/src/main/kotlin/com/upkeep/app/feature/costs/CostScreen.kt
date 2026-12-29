package com.upkeep.app.feature.costs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.cost.CurrencyTotal
import com.upkeep.app.core.model.cost.ItemCost
import com.upkeep.app.core.model.cost.YearCost
import com.upkeep.app.core.model.formatMoney

/**
 * Costs: by year, then by thing.
 *
 * Every amount on this screen is per currency, because that is the only way they are added up.
 * If a completion was never priced it is counted in a footnote rather than shown as zero, which
 * would quietly make the total wrong.
 */
@Composable
fun CostScreen(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CostViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    UpkeepScreenScaffold(
        title = stringResource(R.string.costs_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError -> UpkeepErrorState(modifier = contentModifier)

            uiState.isEmpty -> UpkeepEmptyState(
                icon = UpkeepIcons.Sliders,
                title = stringResource(R.string.costs_empty_title),
                message = stringResource(R.string.costs_empty_message),
                modifier = contentModifier,
            )

            else -> LazyColumn(
                modifier = contentModifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = UpkeepSpacing.lg,
                    end = UpkeepSpacing.lg,
                    top = UpkeepSpacing.sm,
                    bottom = UpkeepSpacing.xxl,
                ),
                verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            ) {
                item { SectionLabel(text = stringResource(R.string.costs_by_year)) }
                items(items = uiState.years, key = { cost -> "year-${cost.year}" }) { cost ->
                    YearRow(cost = cost)
                }

                item { SectionLabel(text = stringResource(R.string.costs_by_item)) }
                items(items = uiState.items, key = { cost -> "item-${cost.itemId}" }) { cost ->
                    ItemRow(
                        cost = cost,
                        onClick = cost.itemId.takeIf { id -> id != 0L }?.let { id ->
                            { onOpenItem(id) }
                        },
                    )
                }

                if (uiState.unpriced > 0) {
                    item {
                        Text(
                            text = pluralStringResource(
                                R.plurals.costs_unpriced,
                                uiState.unpriced,
                                uiState.unpriced,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = UpkeepSpacing.sm),
    )
}

@Composable
private fun YearRow(cost: YearCost) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = cost.year.toString(),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.costs_entries,
                        cost.entries,
                        cost.entries,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TotalLines(totals = cost.totals)
        }
    }
}

@Composable
private fun ItemRow(cost: ItemCost, onClick: (() -> Unit)?) {
    val clickableModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(clickableModifier),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            Text(
                text = cost.itemName ?: stringResource(R.string.costs_standalone),
                style = MaterialTheme.typography.titleMedium,
            )
            TotalLines(totals = cost.totals)
        }
    }
}

/** One line per currency. Two currencies never share a line, because they are never added. */
@Composable
private fun TotalLines(totals: List<CurrencyTotal>) {
    if (totals.isEmpty()) {
        Text(
            text = stringResource(R.string.costs_no_amounts),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
        totals.forEach { total ->
            Text(
                text = formatMoney(total.amountMinor, total.currencyCode),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}
