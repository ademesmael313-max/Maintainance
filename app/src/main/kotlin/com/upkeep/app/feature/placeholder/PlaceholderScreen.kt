package com.upkeep.app.feature.placeholder

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.navigation.PlaceholderKind

/**
 * A named, deliberate dead end: the quick action exists and navigates, and the screen says
 * exactly which phase fills it in. Only the scanner is left, and phase 4 replaces it.
 */
@Composable
fun PlaceholderScreen(
    kind: PlaceholderKind,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (kind) {
        PlaceholderKind.SCAN_RECEIPT -> UpkeepScreenScaffold(
            title = stringResource(R.string.action_scan_receipt),
            onBack = onBack,
            modifier = modifier,
        ) { innerPadding ->
            UpkeepEmptyState(
                icon = UpkeepIcons.Scan,
                title = stringResource(R.string.placeholder_title),
                message = stringResource(R.string.placeholder_scan_body),
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
