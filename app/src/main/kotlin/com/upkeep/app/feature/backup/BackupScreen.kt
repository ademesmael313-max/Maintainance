package com.upkeep.app.feature.backup

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.backup.BackupRejectReason
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.theme.UpkeepSpacing

/**
 * Backup and restore, through the system file picker.
 *
 * Both directions use Storage Access Framework, so the app never asks for a storage permission
 * and can only touch the one file the user chose. The screen is deliberately plain about the two
 * things people need to know before pressing a button: a backup includes the images, and a
 * restore adds to what is already here rather than replacing it.
 */
@Composable
fun BackupScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current

    val createLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ZIP_MIME),
        onResult = { uri -> if (uri != null) viewModel.export(uri) },
    )
    val openLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.restore(uri) },
    )

    val message = uiState.message
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message.text(context))
            viewModel.clearMessage()
        }
    }

    UpkeepScreenScaffold(
        title = stringResource(R.string.backup_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = UpkeepSpacing.lg)
                .padding(bottom = UpkeepSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.backup_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = { createLauncher.launch(defaultFileName()) },
                enabled = !uiState.isWorking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.backup_create))
            }

            OutlinedButton(
                onClick = { openLauncher.launch(arrayOf(ZIP_MIME, "application/octet-stream")) },
                enabled = !uiState.isWorking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.backup_restore))
            }

            if (uiState.isWorking) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(top = UpkeepSpacing.sm),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.backup_working),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = stringResource(R.string.backup_restore_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.backup_not_included),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val ZIP_MIME = "application/zip"

/** A name the picker offers, dated so two backups never look alike in a folder. */
private fun defaultFileName(): String = "upkeep-backup-${java.time.LocalDate.now()}.zip"

private fun BackupMessage.text(context: Context): String = when (this) {
    is BackupMessage.Exported -> context.getString(
        R.string.backup_exported,
        summary.items,
        summary.documents,
        summary.media,
    )

    is BackupMessage.Restored -> context.getString(
        R.string.backup_restored,
        summary.items,
        summary.tasks,
        summary.documents,
        summary.media,
    )

    is BackupMessage.Rejected -> context.getString(
        when (reason) {
            BackupRejectReason.NOT_A_BACKUP -> R.string.backup_rejected_not_ours
            BackupRejectReason.NEWER_VERSION -> R.string.backup_rejected_newer
            BackupRejectReason.DAMAGED -> R.string.backup_rejected_damaged
            BackupRejectReason.TOO_LARGE -> R.string.backup_rejected_too_large
        },
    )

    BackupMessage.Failed -> context.getString(R.string.backup_failed)
}
