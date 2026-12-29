package com.upkeep.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.upkeep.app.R
import com.upkeep.app.core.common.CommonCurrencyCodes
import com.upkeep.app.core.common.currencyLabel
import com.upkeep.app.core.common.formatTimeOfDay
import com.upkeep.app.core.design.theme.UpkeepSpacing
import java.util.Locale

@Composable
fun CurrencyPickerDialog(
    currentCode: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var selectedCode by rememberSaveable { mutableStateOf(currentCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_choose_currency)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(items = CommonCurrencyCodes, key = { code -> code }) { code ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selectedCode == code,
                                role = Role.RadioButton,
                                onClick = { selectedCode = code },
                            )
                            .heightIn(min = UpkeepSpacing.touchTarget)
                            .padding(vertical = UpkeepSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selectedCode == code, onClick = null)
                        Text(
                            text = currencyLabel(code),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = UpkeepSpacing.md),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedCode) }) {
                Text(text = stringResource(R.string.action_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun ReminderTimeDialog(
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var draftHour by rememberSaveable(hour) { mutableIntStateOf(hour) }
    var draftMinute by rememberSaveable(minute) { mutableIntStateOf(minute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_choose_reminder_time)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatTimeOfDay(draftHour, draftMinute),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(UpkeepSpacing.lg))
                Row(horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md)) {
                    Stepper(
                        label = stringResource(R.string.settings_hour),
                        value = String.format(Locale.getDefault(), "%02d", draftHour),
                        onDecrease = { draftHour = (draftHour + 23) % 24 },
                        onIncrease = { draftHour = (draftHour + 1) % 24 },
                    )
                    Stepper(
                        label = stringResource(R.string.settings_minutes),
                        value = String.format(Locale.getDefault(), "%02d", draftMinute),
                        onDecrease = { draftMinute = (draftMinute + 55) % 60 },
                        onIncrease = { draftMinute = (draftMinute + 5) % 60 },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(draftHour, draftMinute) }) {
                Text(text = stringResource(R.string.action_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val decreaseLabel = stringResource(R.string.cd_decrease)
    val increaseLabel = stringResource(R.string.cd_increase)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            IconButton(
                onClick = onDecrease,
                modifier = Modifier.semantics { contentDescription = decreaseLabel },
            ) {
                Text(text = "\u2212", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 40.dp),
            )
            IconButton(
                onClick = onIncrease,
                modifier = Modifier.semantics { contentDescription = increaseLabel },
            ) {
                Text(text = "+", style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}
