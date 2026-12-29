package com.upkeep.app.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.RoomWithItemCount

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onAddItem: () -> Unit,
    onOpenItem: (Long) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_home),
        onOpenSettings = onOpenSettings,
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError -> UpkeepErrorState(
                modifier = contentModifier,
                onRetry = viewModel::retry,
            )

            uiState.isEmpty -> UpkeepEmptyState(
                icon = UpkeepIcons.Home,
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                modifier = contentModifier,
                actionLabel = stringResource(R.string.action_add_item),
                onAction = onAddItem,
            )

            else -> HomeContent(
                state = uiState,
                onOpenItem = onOpenItem,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onOpenItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 168.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = UpkeepSpacing.lg,
            top = UpkeepSpacing.sm,
            end = UpkeepSpacing.lg,
            // Room for the action button above the navigation suite.
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = pluralStringResource(
                    R.plurals.items_tracked,
                    state.items.size,
                    state.items.size,
                    state.rooms.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle(text = stringResource(R.string.home_rooms_title))
        }

        items(items = state.rooms, key = { room -> "room-${room.id}" }) { room ->
            RoomCard(room = room)
        }

        if (state.items.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionTitle(text = stringResource(R.string.home_things_title))
            }

            items(items = state.items, key = { item -> "item-${item.id}" }) { item ->
                ItemRow(item = item, onClick = { onOpenItem(item.id) })
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = UpkeepSpacing.md, bottom = UpkeepSpacing.xs),
    )
}

@Composable
private fun RoomCard(
    room: RoomWithItemCount,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(UpkeepSpacing.lg)) {
            RoomInitial(name = room.name)
            Spacer(modifier = Modifier.height(UpkeepSpacing.md))
            Text(
                text = room.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(UpkeepSpacing.xs))
            Text(
                text = pluralStringResource(R.plurals.item_count, room.itemCount, room.itemCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ItemRow(
    item: ItemEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(UpkeepSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoImage(
            path = item.photoPath,
            contentDescription = stringResource(R.string.cd_item_photo, item.name),
            modifier = Modifier.size(56.dp),
            shape = MaterialTheme.shapes.medium,
        )
        val categoryLabel = stringResource(item.category.labelRes())
        val subtitle = listOfNotNull(item.brand, item.model)
            .joinToString(separator = " · ")
            .ifBlank { categoryLabel }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = UpkeepSpacing.md),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A letter tile, so rooms read apart without a second icon set. */
@Composable
private fun RoomInitial(name: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
    }
}
