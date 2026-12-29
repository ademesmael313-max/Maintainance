package com.upkeep.app.feature.item

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.model.deviceCurrencyCode
import com.upkeep.app.core.model.formatMoney
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing

/**
 * The item screen, scoped to what phase 1 can honestly show: the photo, the identity of the
 * thing and what was paid for it. Warranty countdown, tasks, history and documents follow.
 */
@Composable
fun ItemDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ItemDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    UpkeepScreenScaffold(
        title = stringResource(R.string.item_detail_title),
        onBack = onBack,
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

            is ItemDetailUiState.Content -> ItemDetailContent(
                item = state.item,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun ItemDetailContent(
    item: ItemEntity,
    modifier: Modifier = Modifier,
) {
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
                .aspectRatio(16f / 9f),
            shape = MaterialTheme.shapes.large,
            iconSize = 48.dp,
        )

        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
            Text(text = item.name, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(item.category.labelRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                DetailRow(labelRes = R.string.item_label_brand, value = item.brand)
                DetailRow(labelRes = R.string.item_label_model, value = item.model)
                DetailRow(labelRes = R.string.item_label_serial, value = item.serialNumber)
                DetailRow(
                    labelRes = R.string.item_label_purchased,
                    value = item.purchaseDate?.toString(),
                )
                DetailRow(
                    labelRes = R.string.item_label_price,
                    value = item.priceMinor?.let { minor ->
                        formatMoney(minor, item.currencyCode ?: deviceCurrencyCode())
                    },
                )
                DetailRow(
                    labelRes = R.string.item_label_warranty,
                    value = item.warrantyEndDate?.toString(),
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(UpkeepSpacing.lg)) {
                Text(
                    text = stringResource(R.string.item_detail_next_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.item_detail_next_message),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = UpkeepSpacing.xs),
                )
            }
        }
    }
}

@Composable
private fun DetailRow(
    labelRes: Int,
    value: String?,
) {
    if (!value.isNullOrBlank()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.md),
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
