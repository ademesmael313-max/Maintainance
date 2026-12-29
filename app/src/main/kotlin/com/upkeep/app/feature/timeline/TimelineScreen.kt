package com.upkeep.app.feature.timeline

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.ui.component.UpkeepEmptyState
import com.upkeep.app.ui.component.UpkeepScreenScaffold
import com.upkeep.app.ui.component.rememberComingSoonAction
import com.upkeep.app.ui.icon.UpkeepIcons

/**
 * The next 90 days of upkeep: overdue, this week, this month, later. Phase 3 brings the
 * month strip, swipes and completion; for now the screen states honestly that it is empty.
 */
@Composable
fun TimelineScreen(onOpenSettings: () -> Unit) {
    val addTaskLabel = stringResource(R.string.action_add_task)
    val onAddTask = rememberComingSoonAction(R.string.action_add_task)

    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_timeline),
        onOpenSettings = onOpenSettings,
    ) { innerPadding ->
        UpkeepEmptyState(
            icon = UpkeepIcons.Timeline,
            title = stringResource(R.string.timeline_empty_title),
            message = stringResource(R.string.timeline_empty_message),
            modifier = Modifier.padding(innerPadding),
            actionLabel = addTaskLabel,
            onAction = onAddTask,
        )
    }
}
