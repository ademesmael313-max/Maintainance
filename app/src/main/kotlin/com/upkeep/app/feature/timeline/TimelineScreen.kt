package com.upkeep.app.feature.timeline

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.ProgressRing
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.dueDateLabel
import com.upkeep.app.core.design.component.intervalSummary
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepMotion
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.timeline.HealthScore
import com.upkeep.app.core.model.timeline.SnoozeOption
import com.upkeep.app.core.model.timeline.TimelineGroup
import com.upkeep.app.core.model.timeline.TimelineSection
import com.upkeep.app.core.model.timeline.TimelineTask
import com.upkeep.app.core.model.timeline.snoozeTarget
import com.upkeep.app.core.notifications.rememberNotificationPermissionState
import com.upkeep.app.feature.completion.CompletionSheet
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * The screen the app is opened for: the next 90 days, grouped, with the month strip in step and
 * two ways to act on every row — a swipe for people who like swipes, buttons for everyone else.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    onOpenSettings: () -> Unit,
    onAddTask: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenBatch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TimelineViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current
    val permission = rememberNotificationPermissionState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.action_undo)

    // A device date change while the app sits in the background must regroup the list.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshToday()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is TimelineEvent.Completed -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.task_completed_next,
                            formatDate(event.completion.nextDueDate),
                        ),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoCompletion(event.completion)
                    }
                }

                is TimelineEvent.Snoozed -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.snoozed_until,
                            formatDate(event.snooze.newDueDate),
                        ),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoSnooze(event.snooze)
                    }
                }

                TimelineEvent.Failed -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.completion_failed),
                    )
                }
            }
        }
    }

    val sections = uiState.sections
    val selectedMonth by remember(sections) {
        derivedStateOf { monthAtItem(sections, listState.firstVisibleItemIndex) }
    }

    // The strip compresses as the list moves under it: the first ~240 dp of scroll squeezes it
    // out of the way, then it stays compressed while the user reads. It is a graphics-layer
    // scale, so nothing is re-measured on the way — which is what keeps a long scroll at frame
    // rate instead of relayouting the list every frame.
    val reduceMotion = LocalReduceMotion.current
    val rawCompression by remember(listState) {
        derivedStateOf {
            (listState.firstVisibleItemIndex * 100 + listState.firstVisibleItemScrollOffset) / 300f
        }
    }
    val compression by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else rawCompression.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = UpkeepMotion.DurationQuick),
        label = "monthStripCompression",
    )

    UpkeepScreenScaffold(
        title = stringResource(R.string.destination_timeline),
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        actions = {
            IconButton(onClick = onOpenBatch) {
                Icon(
                    imageVector = UpkeepIcons.Calendar,
                    contentDescription = stringResource(R.string.cd_batch),
                )
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)

        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError -> UpkeepErrorState(
                modifier = contentModifier,
                onRetry = viewModel::retry,
            )

            !uiState.hasTasks -> UpkeepEmptyState(
                icon = UpkeepIcons.Timeline,
                title = stringResource(R.string.timeline_empty_title),
                message = stringResource(R.string.timeline_empty_message),
                modifier = contentModifier,
                actionLabel = stringResource(R.string.action_add_task),
                onAction = onAddTask,
            )

            else -> Column(modifier = contentModifier.fillMaxSize()) {
                if (!permission.granted) {
                    NotificationOffBanner(
                        canAsk = permission.canAsk,
                        onTurnOn = permission.request,
                        onOpenSettings = permission.openSettings,
                    )
                }

                HealthCard(
                    health = uiState.health,
                    modifier = Modifier.padding(
                        start = UpkeepSpacing.lg,
                        end = UpkeepSpacing.lg,
                        bottom = UpkeepSpacing.md,
                    ),
                )

                MonthStrip(
                    months = uiState.months,
                    selected = selectedMonth,
                    compression = compression,
                    onSelect = { month ->
                        indexForMonth(sections, month)?.let { index ->
                            scope.launch { listState.animateScrollToItem(index) }
                        }
                    },
                    modifier = Modifier.padding(bottom = UpkeepSpacing.sm),
                )

                if (uiState.isQuiet) {
                    QuietCard(
                        modifier = Modifier.padding(
                            horizontal = UpkeepSpacing.lg,
                            vertical = UpkeepSpacing.md,
                        ),
                    )
                } else {
                    TimelineList(
                        sections = sections,
                        listState = listState,
                        today = uiState.today,
                        onCompleteNow = viewModel::completeNow,
                        onComplete = viewModel::showCompletion,
                        onSnooze = viewModel::showSnooze,
                        onOpen = { task -> onOpenTask(task.id) },
                    )
                }
            }
        }
    }

    uiState.completionTarget?.let { task ->
        CompletionSheet(
            title = task.title,
            subtitle = task.itemName,
            currencyCode = uiState.currencyCode,
            onDismiss = viewModel::dismissCompletion,
            onConfirm = viewModel::complete,
        )
    }

    uiState.snoozeTarget?.let { task ->
        SnoozeSheet(
            task = task,
            onDismiss = viewModel::dismissSnooze,
            onSelect = { option -> viewModel.snooze(task, option) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineList(
    sections: List<TimelineSection>,
    listState: LazyListState,
    today: LocalDate,
    onCompleteNow: (TimelineTask) -> Unit,
    onComplete: (TimelineTask) -> Unit,
    onSnooze: (TimelineTask) -> Unit,
    onOpen: (TimelineTask) -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        // Room for the action button above the navigation suite.
        contentPadding = PaddingValues(bottom = 112.dp),
    ) {
        sections.forEach { section ->
            stickyHeader(key = "header-${section.group.name}") {
                SectionHeader(section = section)
            }
            items(items = section.tasks, key = { task -> "task-${task.id}" }) { task ->
                SwipeableTaskRow(
                    task = task,
                    today = today,
                    // Rows animate to their new place instead of jumping: completing one task
                    // closes the gap it left, and a row that moves group slides there.
                    modifier = Modifier.animateItem(),
                    onCompleteNow = { onCompleteNow(task) },
                    onComplete = { onComplete(task) },
                    onSnooze = { onSnooze(task) },
                    onOpen = { onOpen(task) },
                )
            }
        }
    }
}

/** Sticky, and opaque so rows never show through while it is stuck to the top. */
@Composable
private fun SectionHeader(section: TimelineSection) {
    val overdue = section.group == TimelineGroup.OVERDUE

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = UpkeepSpacing.lg,
                    end = UpkeepSpacing.lg,
                    top = UpkeepSpacing.md,
                    bottom = UpkeepSpacing.xs,
                ),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(section.group.labelRes()),
                style = MaterialTheme.typography.titleSmall,
                color = if (overdue) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Text(
                text = stringResource(R.string.timeline_section_count, section.tasks.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTaskRow(
    task: TimelineTask,
    today: LocalDate,
    modifier: Modifier = Modifier,
    onCompleteNow: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onOpen: () -> Unit,
) {
    val completeLabel = stringResource(R.string.swipe_to_complete)
    val snoozeLabel = stringResource(R.string.swipe_to_snooze)

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onCompleteNow()
                SwipeToDismissBoxValue.EndToStart -> onSnooze()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // Never leave the row dismissed: the list redraws from the database, so the row
            // either moves group or disappears on its own.
            false
        },
    )

    SwipeToDismissBox(
        modifier = modifier,
        state = dismissState,
        backgroundContent = {
            SwipeBackground(
                direction = dismissState.dismissDirection,
                completeLabel = completeLabel,
                snoozeLabel = snoozeLabel,
            )
        },
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
    ) {
        TaskCard(
            task = task,
            today = today,
            onOpen = onOpen,
            onComplete = onComplete,
            onSnooze = onSnooze,
        )
    }
}

@Composable
private fun SwipeBackground(
    direction: SwipeToDismissBoxValue,
    completeLabel: String,
    snoozeLabel: String,
) {
    val completing = direction == SwipeToDismissBoxValue.StartToEnd
    val color = if (completing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.large)
            .background(color)
            .padding(horizontal = UpkeepSpacing.lg),
        contentAlignment = if (completing) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (completing) UpkeepIcons.Check else UpkeepIcons.Clock,
                contentDescription = null,
            )
            Text(
                text = if (completing) completeLabel else snoozeLabel,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun TaskCard(
    task: TimelineTask,
    today: LocalDate,
    onOpen: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
) {
    val overdue = task.dueDate.isBefore(today)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.xs)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(
                start = UpkeepSpacing.lg,
                top = UpkeepSpacing.md,
                bottom = UpkeepSpacing.md,
                end = UpkeepSpacing.sm,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    task.itemName,
                    intervalSummary(task.intervalValue, task.intervalUnit),
                ).joinToString(" · ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.padding(top = UpkeepSpacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (overdue) {
                        Icon(
                            imageVector = UpkeepIcons.Alert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = dueDateLabel(task.dueDate, today),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (overdue) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            // Visible actions, for anyone who does not swipe — and for TalkBack. The tick opens
            // the completion sheet (so cost, who and a photo are one tap away); the swipe is the
            // one-gesture path for people who just want it done.
            IconButton(onClick = onComplete) {
                Icon(
                    imageVector = UpkeepIcons.Check,
                    contentDescription = stringResource(R.string.cd_complete_task, task.title),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onSnooze) {
                Icon(
                    imageVector = UpkeepIcons.Clock,
                    contentDescription = stringResource(R.string.cd_snooze_task, task.title),
                )
            }
        }
    }
}

@Composable
private fun HealthCard(health: HealthScore, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
        ) {
            if (!health.hasTasks) {
                // No number to invent: say what the number will mean.
                Text(
                    text = stringResource(R.string.timeline_health_empty_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.timeline_health_empty_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.timeline_health_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(
                                R.string.timeline_health_percent,
                                health.percent ?: 0,
                            ),
                            style = MaterialTheme.typography.displaySmall,
                        )
                    }
                    // The ring is the same number as the text, drawn as a share: finishing a
                    // task moves it, and the move is the feedback.
                    ProgressRing(
                        progress = (health.percent ?: 0) / 100f,
                        size = 64.dp,
                        strokeWidth = 7.dp,
                        content = {
                            Icon(
                                imageVector = UpkeepIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                    )
                }
                Text(
                    text = if (health.overdueTasks == 0) {
                        stringResource(R.string.timeline_health_on_time)
                    } else {
                        stringResource(
                            R.string.timeline_health_overdue,
                            health.overdueTasks,
                            health.activeTasks,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NotificationOffBanner(
    canAsk: Boolean,
    onTurnOn: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.sm),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(
                start = UpkeepSpacing.lg,
                top = UpkeepSpacing.md,
                bottom = UpkeepSpacing.md,
                end = UpkeepSpacing.sm,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.timeline_notifications_off),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.timeline_notifications_off_message),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = if (canAsk) onTurnOn else onOpenSettings) {
                Text(
                    text = stringResource(
                        if (canAsk) {
                            R.string.timeline_notifications_off_action
                        } else {
                            R.string.timeline_notifications_settings_action
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun QuietCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.timeline_quiet_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.timeline_quiet_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnoozeSheet(
    task: TimelineTask,
    onDismiss: () -> Unit,
    onSelect: (SnoozeOption) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = UpkeepSpacing.xl)
                .padding(bottom = UpkeepSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.snooze_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = UpkeepSpacing.md),
            )
            SnoozeOption.entries.forEach { option ->
                val target = snoozeTarget(task.dueDate, LocalDate.now(), option)
                Surface(
                    onClick = { onSelect(option) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = UpkeepSpacing.xs),
                ) {
                    Row(
                        modifier = Modifier.padding(UpkeepSpacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = stringResource(option.labelRes()))
                        Text(
                            text = formatDate(target),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun TimelineGroup.labelRes(): Int = when (this) {
    TimelineGroup.OVERDUE -> R.string.timeline_section_overdue
    TimelineGroup.THIS_WEEK -> R.string.timeline_section_this_week
    TimelineGroup.THIS_MONTH -> R.string.timeline_section_this_month
    TimelineGroup.LATER -> R.string.timeline_section_later
}

private fun SnoozeOption.labelRes(): Int = when (this) {
    SnoozeOption.TOMORROW -> R.string.snooze_tomorrow
    SnoozeOption.NEXT_WEEK -> R.string.snooze_next_week
    SnoozeOption.NEXT_MONTH -> R.string.snooze_next_month
}

/** Which month the first visible row belongs to; headers borrow the month of their first task. */
private fun monthAtItem(sections: List<TimelineSection>, index: Int): YearMonth? {
    var cursor = 0
    sections.forEach { section ->
        val headerIndex = cursor
        val firstTaskIndex = headerIndex + 1
        val lastTaskIndex = firstTaskIndex + section.tasks.size - 1
        if (index in headerIndex..lastTaskIndex) {
            val task = if (index <= headerIndex) {
                section.tasks.firstOrNull()
            } else {
                section.tasks.getOrNull(index - firstTaskIndex)
            }
            return task?.let { YearMonth.from(it.dueDate) }
        }
        cursor = lastTaskIndex + 1
    }
    return null
}

/** The list index to scroll to for a month chip, or the first later task if the month is empty. */
private fun indexForMonth(sections: List<TimelineSection>, month: YearMonth): Int? {
    var cursor = 0
    var fallback: Int? = null
    sections.forEach { section ->
        val headerIndex = cursor
        section.tasks.forEachIndexed { offset, task ->
            val taskMonth = YearMonth.from(task.dueDate)
            if (taskMonth == month) return headerIndex + 1 + offset
            if (fallback == null && taskMonth.isAfter(month)) fallback = headerIndex + 1 + offset
        }
        cursor = headerIndex + 1 + section.tasks.size
    }
    return fallback
}
