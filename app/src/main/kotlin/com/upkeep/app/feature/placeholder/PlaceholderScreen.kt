package com.upkeep.app.feature.placeholder

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.navigation.PlaceholderKind

/**
 * A named, deliberate dead end: the quick action exists and navigates, and the screen says
 * exactly which phase fills it in. Replaced one at a time in phases 2 and 4.
 */
@Composable
fun PlaceholderScreen(
    kind: PlaceholderKind,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector
    val titleRes: Int
    val bodyRes: Int

    when (kind) {
        PlaceholderKind.SCAN_RECEIPT -> {
            icon = UpkeepIcons.Scan
            titleRes = R.string.action_scan_receipt
            bodyRes = R.string.placeholder_scan_body
        }

        PlaceholderKind.ADD_ITEM -> {
            icon = UpkeepIcons.Item
            titleRes = R.string.action_add_item
            bodyRes = R.string.placeholder_add_item_body
        }

        PlaceholderKind.ADD_TASK -> {
            icon = UpkeepIcons.Clock
            titleRes = R.string.action_add_task
            bodyRes = R.string.placeholder_add_task_body
        }
    }

    UpkeepScreenScaffold(
        title = stringResource(titleRes),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        UpkeepEmptyState(
            icon = icon,
            title = stringResource(R.string.placeholder_title),
            message = stringResource(bodyRes),
            modifier = Modifier.padding(innerPadding),
        )
    }
}
