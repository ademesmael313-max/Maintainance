package com.upkeep.app.core.design.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.IntervalUnit
import java.time.LocalDate

/**
 * The one text field. Errors are always given as words, never as a red border alone, and
 * supporting text is where hints live.
 */
@Composable
fun UpkeepTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    supportingText: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(text = label) },
        placeholder = if (placeholder != null) {
            { Text(text = placeholder) }
        } else {
            null
        },
        isError = isError,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        maxLines = if (singleLine) 1 else 6,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        supportingText = when {
            isError && errorText != null -> {
                { Text(text = errorText) }
            }

            supportingText != null -> {
                { Text(text = supportingText) }
            }

            else -> null
        },
        shape = MaterialTheme.shapes.medium,
    )
}

/**
 * A date is not typed, it is picked. Rendered as a button so the tap target is the whole
 * row and TalkBack reads "Warranty ends, 12 March 2026, button".
 */
@Composable
fun UpkeepDateField(
    label: String,
    date: LocalDate?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UpkeepSpacing.touchTarget),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(
                horizontal = UpkeepSpacing.lg,
                vertical = UpkeepSpacing.md,
            ),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = date?.let(::formatDate) ?: stringResource(R.string.date_not_set),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Icon(imageVector = UpkeepIcons.Calendar, contentDescription = null)
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = UpkeepSpacing.lg, top = UpkeepSpacing.xs),
            )
        }
    }
}

/** A number plus a unit: "every 3 months", with the chips scrollable on narrow screens. */
@Composable
fun UpkeepIntervalInput(
    value: String,
    onValueChange: (String) -> Unit,
    unit: IntervalUnit,
    onUnitChange: (IntervalUnit) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorText: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            UpkeepTextField(
                value = value,
                onValueChange = onValueChange,
                label = stringResource(R.string.task_interval_label),
                modifier = Modifier.width(140.dp),
                isError = isError,
                errorText = errorText,
                keyboardType = KeyboardType.Number,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = UpkeepSpacing.sm)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
        ) {
            IntervalUnit.entries.forEach { option ->
                FilterChip(
                    selected = option == unit,
                    onClick = { onUnitChange(option) },
                    label = { Text(text = stringResource(option.labelRes())) },
                )
            }
        }
    }
}

/** Titled card used for each block of a form or detail screen. */
@Composable
fun UpkeepSectionCard(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    androidx.compose.material3.Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        ) {
            if (title != null) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
            }
            content()
        }
    }
}

/**
 * The pinned save bar at the bottom of an editor. Save stays disabled until the one required
 * field has a value, and a failed write is reported here instead of in a transient toast.
 */
@Composable
fun UpkeepSaveBar(
    enabled: Boolean,
    isSaving: Boolean,
    errorText: String?,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            if (errorText != null) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = onSave,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        }
    }
}
