package com.upkeep.app.feature.vault

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons

/**
 * Receipts, warranties and manuals, filtered and searchable. Phase 4 fills the grid; the empty
 * state already explains what belongs here.
 */
@Composable
fun VaultScreen(
    onOpenSettings: () -> Unit,
    onScanReceipt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_vault),
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    ) { innerPadding ->
        UpkeepEmptyState(
            icon = UpkeepIcons.Vault,
            title = stringResource(R.string.vault_empty_title),
            message = stringResource(R.string.vault_empty_message),
            modifier = Modifier.padding(innerPadding),
            actionLabel = stringResource(R.string.action_scan_receipt),
            onAction = onScanReceipt,
        )
    }
}
