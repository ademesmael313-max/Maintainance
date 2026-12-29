package com.upkeep.app.feature.completion

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.upkeep.app.R
import com.upkeep.app.core.common.currencyLabel
import com.upkeep.app.core.common.parseMoneyToMinor
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.UpkeepDateField
import com.upkeep.app.core.design.component.UpkeepDatePickerDialog
import com.upkeep.app.core.design.component.UpkeepTextField
import com.upkeep.app.core.design.theme.UpkeepSpacing
import coil.compose.AsyncImage
import java.time.LocalDate

/**
 * What the user filled in. Everything is optional except the date, which defaults to today, and
 * the photo is still a picker [Uri] here — the caller copies it into app-private storage.
 */
data class CompletionDraft(
    val doneOn: LocalDate,
    val costText: String = "",
    val performedBy: String = "",
    val note: String = "",
    val photoUri: Uri? = null,
)

/**
 * The completion sheet, shared by the Timeline and the item screen so "mark done" always looks
 * and behaves the same: date, cost, who did it, a note and an optional photo. It stays two taps
 * for people in a hurry and opens up for people who keep records.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompletionSheet(
    title: String,
    subtitle: String?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (CompletionDraft) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var doneOnEpochDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var cost by rememberSaveable { mutableStateOf("") }
    var performedBy by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var costInvalid by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val doneOn = LocalDate.ofEpochDay(doneOnEpochDay)

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) photoUri = uri.toString() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpkeepSpacing.xl)
                .padding(bottom = UpkeepSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        ) {
            Text(text = stringResource(R.string.completion_title), style = MaterialTheme.typography.headlineSmall)
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            UpkeepDateField(
                label = stringResource(R.string.completion_date),
                date = doneOn,
                onClick = { showDatePicker = true },
            )

            UpkeepTextField(
                value = cost,
                onValueChange = {
                    cost = it
                    costInvalid = false
                },
                label = stringResource(R.string.completion_cost),
                isError = costInvalid,
                errorText = stringResource(R.string.item_price_invalid),
                supportingText = currencyLabel(currencyCode),
                keyboardType = KeyboardType.Decimal,
            )

            UpkeepTextField(
                value = performedBy,
                onValueChange = { performedBy = it },
                label = stringResource(R.string.completion_who),
            )

            UpkeepTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.completion_note),
                singleLine = false,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val picked = photoUri?.let(Uri::parse)
                if (picked == null) {
                    PhotoImage(
                        path = null,
                        contentDescription = stringResource(R.string.cd_completion_photo_picked),
                        modifier = Modifier.size(64.dp),
                        shape = MaterialTheme.shapes.medium,
                    )
                } else {
                    // Straight from the picker: the copy into app storage happens on confirm.
                    AsyncImage(
                        model = picked,
                        contentDescription = stringResource(R.string.cd_completion_photo_picked),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(MaterialTheme.shapes.medium),
                    )
                }
                Column {
                    TextButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(
                                if (photoUri == null) {
                                    R.string.completion_photo_add
                                } else {
                                    R.string.completion_photo_change
                                },
                            ),
                        )
                    }
                    if (photoUri != null) {
                        TextButton(onClick = { photoUri = null }) {
                            Text(text = stringResource(R.string.completion_photo_remove))
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val trimmedCost = cost.trim()
                    val parsed = if (trimmedCost.isEmpty()) {
                        null
                    } else {
                        parseMoneyToMinor(trimmedCost, currencyCode)
                    }
                    if (trimmedCost.isNotEmpty() && parsed == null) {
                        costInvalid = true
                    } else {
                        onConfirm(
                            CompletionDraft(
                                doneOn = doneOn,
                                costText = trimmedCost,
                                performedBy = performedBy.trim(),
                                note = note.trim(),
                                photoUri = photoUri?.let(Uri::parse),
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.completion_confirm))
            }
        }
    }

    if (showDatePicker) {
        UpkeepDatePickerDialog(
            initialDate = doneOn,
            onDismiss = { showDatePicker = false },
            onDateSelected = { date ->
                // A completion cannot be dated in the future.
                doneOnEpochDay = if (date.isAfter(LocalDate.now())) {
                    LocalDate.now().toEpochDay()
                } else {
                    date.toEpochDay()
                }
            },
        )
    }
}
