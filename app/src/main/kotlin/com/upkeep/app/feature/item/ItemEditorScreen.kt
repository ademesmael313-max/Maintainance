package com.upkeep.app.feature.item

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.currencyLabel
import com.upkeep.app.core.design.component.DiscardChangesDialog
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.UpkeepConfirmDialog
import com.upkeep.app.core.design.component.UpkeepDateField
import com.upkeep.app.core.design.component.UpkeepDatePickerDialog
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepSaveBar
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.UpkeepSectionCard
import com.upkeep.app.core.design.component.UpkeepTextField
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.ItemCategory
import java.time.LocalDate

private enum class ItemDateTarget { PURCHASE, WARRANTY }

/**
 * Add or edit an item. Only the name is required: every other field is optional because a
 * half-remembered purchase is still worth tracking.
 */
@Composable
fun ItemEditorScreen(
    onBack: () -> Unit,
    onSaved: (itemId: Long, wasNew: Boolean) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ItemEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val form = uiState.form

    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var dateTarget by rememberSaveable { mutableStateOf<ItemDateTarget?>(null) }

    val attemptBack: () -> Unit = {
        if (uiState.isDirty) showDiscard = true else onBack()
    }
    BackHandler { attemptBack() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) viewModel.onPhotoPicked(uri) }

    LaunchedEffect(uiState.savedItemId) {
        val savedId = uiState.savedItemId
        if (savedId != null) onSaved(savedId, uiState.savedAsNew)
    }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onDeleted()
    }

    UpkeepScreenScaffold(
        title = stringResource(
            if (uiState.isNew) R.string.item_add_title else R.string.item_edit_title,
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
                    PhotoBlock(
                        photoPath = form.photoPath,
                        itemName = form.name,
                        onPick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onRemove = viewModel::removePhoto,
                    )

                    UpkeepSectionCard(title = stringResource(R.string.item_section_identity)) {
                        UpkeepTextField(
                            value = form.name,
                            onValueChange = viewModel::updateName,
                            label = stringResource(R.string.item_name_label),
                            placeholder = stringResource(R.string.item_name_placeholder),
                            isError = uiState.showNameError,
                            errorText = stringResource(R.string.item_name_required),
                        )

                        Text(
                            text = stringResource(R.string.item_field_category),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
                        ) {
                            ItemCategory.entries.forEach { category ->
                                FilterChip(
                                    selected = category == form.category,
                                    onClick = { viewModel.updateCategory(category) },
                                    label = { Text(text = stringResource(category.labelRes())) },
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.item_field_room),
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
                                selected = form.roomId == null,
                                onClick = { viewModel.updateRoom(null) },
                                label = { Text(text = stringResource(R.string.item_no_room)) },
                            )
                            uiState.rooms.forEach { room ->
                                FilterChip(
                                    selected = room.id == form.roomId,
                                    onClick = { viewModel.updateRoom(room.id) },
                                    label = { Text(text = room.name) },
                                )
                            }
                        }
                    }

                    UpkeepSectionCard(title = stringResource(R.string.item_section_details)) {
                        UpkeepTextField(
                            value = form.brand,
                            onValueChange = viewModel::updateBrand,
                            label = stringResource(R.string.item_field_brand),
                        )
                        UpkeepTextField(
                            value = form.model,
                            onValueChange = viewModel::updateModel,
                            label = stringResource(R.string.item_field_model),
                        )
                        UpkeepTextField(
                            value = form.serial,
                            onValueChange = viewModel::updateSerial,
                            label = stringResource(R.string.item_field_serial),
                        )
                        UpkeepDateField(
                            label = stringResource(R.string.item_field_purchase_date),
                            date = form.purchaseDate,
                            onClick = { dateTarget = ItemDateTarget.PURCHASE },
                        )
                        UpkeepDateField(
                            label = stringResource(R.string.item_field_warranty),
                            date = form.warrantyEndDate,
                            onClick = { dateTarget = ItemDateTarget.WARRANTY },
                            errorText = if (uiState.warrantyError) {
                                stringResource(R.string.item_warranty_before_purchase)
                            } else {
                                null
                            },
                        )
                        UpkeepTextField(
                            value = form.technicianContact,
                            onValueChange = viewModel::updateTechnicianContact,
                            label = stringResource(R.string.item_field_technician),
                            supportingText = stringResource(R.string.item_field_technician_hint),
                        )
                    }

                    UpkeepSectionCard(title = stringResource(R.string.item_section_money)) {
                        UpkeepTextField(
                            value = form.price,
                            onValueChange = viewModel::updatePrice,
                            label = stringResource(R.string.item_field_price),
                            isError = uiState.priceError,
                            errorText = stringResource(R.string.item_price_invalid),
                            supportingText = currencyLabel(uiState.currencyCode),
                            keyboardType = KeyboardType.Decimal,
                        )
                    }

                    UpkeepSectionCard(title = stringResource(R.string.item_field_notes)) {
                        UpkeepTextField(
                            value = form.notes,
                            onValueChange = viewModel::updateNotes,
                            label = stringResource(R.string.item_field_notes),
                            singleLine = false,
                        )
                    }
                }

                UpkeepSaveBar(
                    enabled = form.name.isNotBlank() && !uiState.isSaving,
                    isSaving = uiState.isSaving,
                    errorText = when {
                        uiState.limitReached -> stringResource(R.string.limit_reached)
                        uiState.saveFailed -> stringResource(R.string.save_failed)
                        else -> null
                    },
                    onSave = viewModel::save,
                )
            }
        }
    }

    val target = dateTarget
    if (target != null) {
        UpkeepDatePickerDialog(
            initialDate = when (target) {
                ItemDateTarget.PURCHASE -> form.purchaseDate
                ItemDateTarget.WARRANTY -> form.warrantyEndDate
            } ?: LocalDate.now(),
            onDismiss = { dateTarget = null },
            onDateSelected = { date ->
                when (target) {
                    ItemDateTarget.PURCHASE -> viewModel.updatePurchaseDate(date)
                    ItemDateTarget.WARRANTY -> viewModel.updateWarrantyEnd(date)
                }
            },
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
private fun PhotoBlock(
    photoPath: String?,
    itemName: String,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoImage(
            path = photoPath,
            contentDescription = itemName.takeIf { it.isNotBlank() }?.let { name ->
                stringResource(R.string.cd_item_photo, name)
            },
            modifier = Modifier.size(96.dp),
            shape = MaterialTheme.shapes.large,
        )
        Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
            if (photoPath == null) {
                OutlinedButton(
                    onClick = onPick,
                    modifier = Modifier.heightIn(min = UpkeepSpacing.touchTarget),
                ) {
                    Text(text = stringResource(R.string.item_photo_add))
                }
            } else {
                TextButton(onClick = onPick) {
                    Text(text = stringResource(R.string.item_photo_change))
                }
                TextButton(onClick = onRemove) {
                    Text(text = stringResource(R.string.item_photo_remove))
                }
            }
        }
    }
}
