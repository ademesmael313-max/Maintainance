package com.upkeep.app.core.design.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R

/**
 * The one place that asks "are you sure". Destructive confirmations say exactly what will be
 * lost in [message] rather than a vague "cannot be undone".
 */
@Composable
fun UpkeepConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Shown when a form has unsaved edits and the user tries to leave. */
@Composable
fun DiscardChangesDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    UpkeepConfirmDialog(
        title = stringResource(R.string.discard_title),
        message = stringResource(R.string.discard_message),
        confirmLabel = stringResource(R.string.action_discard),
        onConfirm = onDiscard,
        onDismiss = onKeepEditing,
        destructive = true,
    )
}
