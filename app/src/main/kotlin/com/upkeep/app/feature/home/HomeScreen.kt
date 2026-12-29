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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.motion.sharedItemBounds
import com.upkeep.app.core.design.motion.sharedItemPhoto
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.RoomWithItemCount

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onAddItem: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onSearch: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_home),
        onOpenSettings = onOpenSettings,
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
                onAddRoom = viewModel::showCreateRoom,
                onRenameRoom = viewModel::showRenameRoom,
                onMoveRoom = viewModel::moveRoom,
                onDeleteRoom = viewModel::requestDeleteRoom,
                modifier = contentModifier,
            )
        }
    }

    RoomNameDialog(
        state = uiState.roomDialog,
        onSubmit = viewModel::submitRoomName,
        onDismiss = viewModel::dismissRoomDialog,
    )

    if (uiState.roomPendingDelete != null) {
        UpkeepConfirmDialog(
            title = stringResource(R.string.room_delete_title),
            message = stringResource(R.string.room_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = viewModel::confirmDeleteRoom,
            onDismiss = viewModel::dismissDeleteRoom,
            destructive = true,
        )
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onOpenItem: (Long) -> Unit,
    onAddRoom: () -> Unit,
    onRenameRoom: (RoomWithItemCount) -> Unit,
    onMoveRoom: (Long, Boolean) -> Unit,
    onDeleteRoom: (RoomWithItemCount) -> Unit,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = UpkeepSpacing.md, bottom = UpkeepSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_rooms_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = onAddRoom) {
                    Icon(
                        imageVector = UpkeepIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.action_add_room),
                        modifier = Modifier.padding(start = UpkeepSpacing.xs),
                    )
                }
            }
        }

        if (!state.hasRooms) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(modifier = Modifier.padding(UpkeepSpacing.lg)) {
                        Text(
                            text = stringResource(R.string.room_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.room_empty_message),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = UpkeepSpacing.xs),
                        )
                    }
                }
            }
        }

        items(items = state.rooms, key = { room -> "room-${room.id}" }) { room ->
            RoomCard(
                room = room,
                canMoveEarlier = state.rooms.firstOrNull()?.id != room.id,
                canMoveLater = state.rooms.lastOrNull()?.id != room.id,
                onRename = { onRenameRoom(room) },
                onMoveEarlier = { onMoveRoom(room.id, true) },
                onMoveLater = { onMoveRoom(room.id, false) },
                onDelete = { onDeleteRoom(room) },
            )
        }

        if (state.items.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.home_things_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = UpkeepSpacing.md, bottom = UpkeepSpacing.xs),
                )
            }

            items(items = state.items, key = { item -> "item-${item.id}" }) { item ->
                ItemRow(item = item, onClick = { onOpenItem(item.id) })
            }
        }
    }
}

@Composable
private fun RoomCard(
    room: RoomWithItemCount,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onRename: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(UpkeepSpacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                RoomInitial(name = room.name)
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = UpkeepIcons.Sliders,
                            contentDescription = stringResource(R.string.cd_room_actions, room.name),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.action_edit)) },
                            onClick = {
                                menuOpen = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.room_move_earlier)) },
                            enabled = canMoveEarlier,
                            onClick = {
                                menuOpen = false
                                onMoveEarlier()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.room_move_later)) },
                            enabled = canMoveLater,
                            onClick = {
                                menuOpen = false
                                onMoveLater()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.action_delete)) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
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
            // The container is a shared *bounds* pair with the detail hero, so the card the
            // user tapped is the card that grows; the photo inside it flies separately.
            .sharedItemBounds(key = "item-card-${item.id}")
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(UpkeepSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoImage(
            path = item.photoPath,
            contentDescription = stringResource(R.string.cd_item_photo, item.name),
            modifier = Modifier
                .size(56.dp)
                .sharedItemPhoto(key = "item-photo-${item.id}"),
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

/** Add or rename a room. Duplicates and blanks are answered in place. */
@Composable
private fun RoomNameDialog(
    state: RoomDialogState,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (state is RoomDialogState.None) return

    val initialName = (state as? RoomDialogState.Rename)?.currentName.orEmpty()
    val errorRes = when (state) {
        is RoomDialogState.Create -> state.errorRes
        is RoomDialogState.Rename -> state.errorRes
        RoomDialogState.None -> null
    }
    // Keyed on the mode, not on the whole state: an error message arriving must not wipe
    // what the user typed.
    val modeKey = when (state) {
        is RoomDialogState.Create -> "create"
        is RoomDialogState.Rename -> "rename-${state.roomId}"
        RoomDialogState.None -> "none"
    }
    var name by remember(modeKey) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (state is RoomDialogState.Rename) {
                        R.string.room_rename_title
                    } else {
                        R.string.room_add_title
                    },
                ),
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(text = stringResource(R.string.room_name_label)) },
                placeholder = { Text(text = stringResource(R.string.room_name_hint)) },
                isError = errorRes != null,
                supportingText = if (errorRes != null) {
                    { Text(text = stringResource(errorRes)) }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(name) }) {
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
