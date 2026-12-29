package com.upkeep.app.feature.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.document.DocumentMeta
import com.upkeep.app.core.model.formatMoney
import java.io.File

/**
 * Everything the app has kept: receipts, warranties and manuals, in a grid that filters by kind,
 * thing and year.
 *
 * Filters are applied in memory from one flow of documents. The vault is a personal collection,
 * not a warehouse — a few hundred rows — so filtering in Kotlin keeps the chips instant and the
 * database queries simple, and the rules stay unit-testable.
 */
@Composable
fun VaultScreen(
    onOpenSettings: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onAddDocument: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VaultViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_vault),
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        actions = {
            IconButton(onClick = onSearch) {
                Icon(
                    imageVector = UpkeepIcons.Search,
                    contentDescription = stringResource(R.string.vault_search),
                )
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)

        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError -> UpkeepErrorState(modifier = contentModifier)

            uiState.isEmpty -> UpkeepEmptyState(
                icon = UpkeepIcons.Vault,
                title = stringResource(R.string.vault_empty_title),
                message = stringResource(R.string.vault_empty_message),
                modifier = contentModifier,
                actionLabel = stringResource(R.string.vault_add_document),
                onAction = onAddDocument,
            )

            else -> Column(modifier = contentModifier.fillMaxSize()) {
                FilterBar(
                    uiState = uiState,
                    onType = viewModel::setTypeFilter,
                    onItem = viewModel::setItemFilter,
                    onYear = viewModel::setYearFilter,
                    onClear = viewModel::clearFilters,
                )

                if (uiState.isFilteredEmpty) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(UpkeepSpacing.xl),
                        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.vault_filtered_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.vault_filtered_empty_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = viewModel::clearFilters) {
                            Text(text = stringResource(R.string.vault_filter_clear))
                        }
                    }
                } else {
                    DocumentGrid(
                        documents = uiState.documents,
                        onOpenDocument = onOpenDocument,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterBar(
    uiState: VaultUiState,
    onType: (DocumentType?) -> Unit,
    onItem: (Long?) -> Unit,
    onYear: (Int?) -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = UpkeepSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
        ) {
            item {
                FilterChip(
                    selected = uiState.filter.type == null,
                    onClick = { onType(null) },
                    label = { Text(text = stringResource(R.string.vault_filter_any_type)) },
                )
            }
            items(items = DocumentType.entries, key = { type -> type.name }) { type ->
                FilterChip(
                    selected = uiState.filter.type == type,
                    onClick = { onType(if (uiState.filter.type == type) null else type) },
                    label = { Text(text = stringResource(type.labelRes())) },
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(
                start = UpkeepSpacing.lg,
                end = UpkeepSpacing.lg,
                top = UpkeepSpacing.sm,
                bottom = UpkeepSpacing.sm,
            ),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
        ) {
            item {
                val selectedItemName = uiState.items
                    .firstOrNull { option -> option.id == uiState.filter.itemId }
                    ?.name
                MenuChip(
                    label = selectedItemName ?: stringResource(R.string.vault_filter_any_item),
                    selected = uiState.filter.itemId != null,
                    options = listOf(
                        MenuOption(stringResource(R.string.vault_filter_any_item)) to { onItem(null) },
                    ) + uiState.items.map { option ->
                        MenuOption(option.name) to { onItem(option.id) }
                    },
                )
            }
            item {
                val selectedYear = uiState.filter.year
                MenuChip(
                    label = selectedYear?.toString() ?: stringResource(R.string.vault_filter_any_year),
                    selected = selectedYear != null,
                    options = listOf(
                        MenuOption(stringResource(R.string.vault_filter_any_year)) to { onYear(null) },
                    ) + uiState.years.map { year ->
                        MenuOption(year.toString()) to { onYear(year) }
                    },
                )
            }
            if (uiState.isFiltered) {
                item {
                    TextButton(onClick = onClear) {
                        Text(text = stringResource(R.string.vault_filter_clear))
                    }
                }
            }
            item {
                Text(
                    text = pluralStringResource(
                        R.plurals.vault_count,
                        uiState.documents.size,
                        uiState.documents.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = UpkeepSpacing.md),
                )
            }
        }
    }
}

private data class MenuOption(val label: String)

/** A chip that opens a menu: the filters are mutually exclusive lists, not free text. */
@Composable
private fun MenuChip(
    label: String,
    selected: Boolean,
    options: List<Pair<MenuOption, () -> Unit>>,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (option, action) ->
                DropdownMenuItem(
                    text = { Text(text = option.label) },
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
        }
    }
}

@Composable
private fun DocumentGrid(
    documents: List<VaultDocument>,
    onOpenDocument: (Long) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        contentPadding = PaddingValues(
            start = UpkeepSpacing.lg,
            end = UpkeepSpacing.lg,
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        items(count = documents.size, key = { index -> documents[index].id }) { index ->
            val document = documents[index]
            DocumentCard(document = document, onClick = { onOpenDocument(document.id) })
        }
    }
}

@Composable
private fun DocumentCard(document: VaultDocument, onClick: () -> Unit) {
    val title = document.storeName
        ?.takeIf { name -> name.isNotBlank() }
        ?: stringResource(document.type.labelRes())
    val isPdf = DocumentMeta.isPdf(document.mimeType)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.74f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                val thumbnail = document.thumbnailPath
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
                        imageVector = if (isPdf) UpkeepIcons.File else UpkeepIcons.Photo,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(36.dp),
                    )
                }

                if (isPdf) {
                    Surface(
                        shape = RoundedCornerShape(UpkeepSpacing.sm),
                        color = MaterialTheme.colorScheme.secondaryContainer,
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

            Column(
                modifier = Modifier.padding(UpkeepSpacing.md),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = document.itemName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
                    Text(
                        text = formatDate(document.documentDate ?: document.addedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    document.totalMinor?.let { total ->
                        Text(
                            text = "· " + formatMoney(total, document.currencyCode ?: "USD"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (document.pageCount > 1) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.vault_pages,
                            document.pageCount,
                            document.pageCount,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
