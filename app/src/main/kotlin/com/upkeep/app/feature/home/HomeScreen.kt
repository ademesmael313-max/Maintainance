package com.upkeep.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.data.local.model.RoomWithItemCount
import com.upkeep.app.ui.component.UpkeepEmptyState
import com.upkeep.app.ui.component.UpkeepLoadingState
import com.upkeep.app.ui.component.UpkeepScreenScaffold
import com.upkeep.app.ui.component.rememberComingSoonAction
import com.upkeep.app.ui.icon.UpkeepIcons
import com.upkeep.app.ui.theme.UpkeepSpacing

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val addItemLabel = stringResource(R.string.action_add_item)
    val onAddItem = rememberComingSoonAction(R.string.action_add_item)

    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_home),
        onOpenSettings = onOpenSettings,
    ) { innerPadding ->
        when (val state = uiState) {
            HomeUiState.Loading -> UpkeepLoadingState(modifier = Modifier.padding(innerPadding))

            HomeUiState.Empty -> UpkeepEmptyState(
                icon = UpkeepIcons.Home,
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                modifier = Modifier.padding(innerPadding),
                actionLabel = addItemLabel,
                onAction = onAddItem,
            )

            is HomeUiState.Content -> HomeContent(
                state = state,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 168.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = UpkeepSpacing.lg,
            top = UpkeepSpacing.sm,
            end = UpkeepSpacing.lg,
            // Leaves room for the action button and the snackbar above it.
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = pluralStringResource(
                    R.plurals.items_tracked,
                    state.itemCount,
                    state.itemCount,
                    state.rooms.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = UpkeepSpacing.sm),
            )
        }

        items(items = state.rooms, key = { room -> room.id }) { room ->
            RoomCard(room = room)
        }
    }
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
            )
        }
    }
}
