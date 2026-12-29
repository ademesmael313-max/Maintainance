package com.upkeep.app.feature.timeline

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons

/**
 * The next 90 days of upkeep: overdue, this week, this month, later. Phase 3 brings the month
 * strip, the grouping, swipes and completion; for now the screen says what belongs here.
 */
@Composable
fun TimelineScreen(
    onOpenSettings: () -> Unit,
    onAddTask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_timeline),
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    ) { innerPadding ->
        UpkeepEmptyState(
            icon = UpkeepIcons.Timeline,
            title = stringResource(R.string.timeline_empty_title),
            message = stringResource(R.string.timeline_empty_message),
            modifier = Modifier.padding(innerPadding),
            actionLabel = stringResource(R.string.action_add_task),
            onAction = onAddTask,
        )
    }
}
