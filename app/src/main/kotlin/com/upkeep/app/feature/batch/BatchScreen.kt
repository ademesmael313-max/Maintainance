package com.upkeep.app.feature.batch

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepEmptyState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.batch.BatchGroup
import com.upkeep.app.core.model.batch.BatchPlan
import com.upkeep.app.core.model.formatMoney
import com.upkeep.app.core.model.timeline.TimelineTask
import kotlinx.coroutines.launch

/**
 * This weekend: what is due in the next seven days, grouped by the thing it belongs to, with one
 * combined list of parts.
 *
 * The parts list is the point. Five jobs with four different filters is one trip to the shop,
 * not five, and the list can leave the app as text for whoever is doing the buying.
 */
@Composable
fun BatchScreen(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BatchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val chooserTitle = stringResource(R.string.batch_share_chooser)
    val noHandlerMessage = stringResource(R.string.break_no_handler)

    UpkeepScreenScaffold(
        title = stringResource(R.string.batch_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError -> UpkeepErrorState(modifier = contentModifier)

            uiState.plan.isEmpty -> UpkeepEmptyState(
                icon = UpkeepIcons.Calendar,
                title = stringResource(R.string.batch_empty_title),
                message = stringResource(R.string.batch_empty_message),
                modifier = contentModifier,
            )

            else -> BatchBody(
                plan = uiState.plan,
                today = uiState.today,
                onOpenItem = onOpenItem,
                onShare = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText(uiState.plan, uiState.today))
                    }
                    val ok = runCatching {
                        context.startActivity(Intent.createChooser(send, chooserTitle))
                        true
                    }.getOrDefault(false)
                    if (!ok) scope.launch { snackbarHostState.showSnackbar(noHandlerMessage) }
                },
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun BatchBody(
    plan: BatchPlan,
    today: java.time.LocalDate,
    onOpenItem: (Long) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = UpkeepSpacing.lg,
            end = UpkeepSpacing.lg,
            top = UpkeepSpacing.sm,
            bottom = UpkeepSpacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
    ) {
        item {
            Text(
                text = pluralStringResource(R.plurals.batch_jobs, plan.taskCount, plan.taskCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(items = plan.groups, key = { group -> "group-${group.itemId ?: 0L}" }) { group ->
            GroupCard(group = group, today = today, onOpenItem = onOpenItem)
        }

        item {
            PartsCard(plan = plan, onShare = onShare)
        }
    }
}

@Composable
private fun GroupCard(group: BatchGroup, today: java.time.LocalDate, onOpenItem: (Long) -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = group.itemName ?: stringResource(R.string.batch_no_item),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (group.itemId != null && group.itemId != 0L) {
                    val itemId = group.itemId
                    androidx.compose.material3.TextButton(onClick = { onOpenItem(itemId) }) {
                        Text(text = stringResource(R.string.batch_open_item))
                    }
                }
            }

            group.tasks.forEachIndexed { index, task ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                TaskLine(task = task, today = today)
            }

            if (group.parts.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
                    group.parts.forEach { part ->
                        // A badge, not a chip: a part is information, and a control that does
                        // nothing when tapped is a lie to a screen reader.
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = part,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(
                                    horizontal = UpkeepSpacing.sm,
                                    vertical = UpkeepSpacing.xs,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskLine(task: TimelineTask, today: java.time.LocalDate) {
    Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
        Text(
            text = task.title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (task.dueDate.isBefore(today)) {
                stringResource(R.string.batch_overdue, formatDate(task.dueDate))
            } else {
                stringResource(R.string.batch_due, formatDate(task.dueDate))
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (task.dueDate.isBefore(today)) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun PartsCard(plan: BatchPlan, onShare: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
        ) {
            Text(
                text = stringResource(R.string.batch_parts_title),
                style = MaterialTheme.typography.titleMedium,
            )

            if (plan.parts.isEmpty()) {
                Text(
                    text = stringResource(R.string.batch_parts_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            } else {
                plan.parts.forEach { part ->
                    Text(text = "• $part", style = MaterialTheme.typography.bodyLarge)
                }
            }

            if (plan.costs.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.batch_estimate),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                plan.costs.forEach { total ->
                    Text(
                        text = formatMoney(total.amountMinor, total.currencyCode),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            Box(modifier = Modifier.padding(top = UpkeepSpacing.xs)) {
                Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.batch_share))
                }
            }
        }
    }
}

/**
 * The list as a message: the parts, then the jobs that need them. Built from the same plan the
 * screen draws, so what is shared cannot say something the screen does not.
 */
@Composable
private fun shareText(plan: BatchPlan, today: java.time.LocalDate): String {
    val heading = stringResource(R.string.batch_share_heading)
    val partsTitle = stringResource(R.string.batch_parts_title)
    val partsEmpty = stringResource(R.string.batch_parts_empty)
    val noItem = stringResource(R.string.batch_no_item)

    val partLines = if (plan.parts.isEmpty()) {
        listOf(partsEmpty)
    } else {
        plan.parts.map { part -> "• $part" }
    }

    val jobLines = plan.groups.flatMap { group ->
        buildList {
            add(group.itemName ?: noItem)
            group.tasks.forEach { task ->
                val whenLine = if (task.dueDate.isBefore(today)) {
                    stringResource(R.string.batch_overdue, formatDate(task.dueDate))
                } else {
                    stringResource(R.string.batch_due, formatDate(task.dueDate))
                }
                add("• ${task.title} — $whenLine")
            }
        }
    }

    return (listOf(heading, "", partsTitle) + partLines + listOf("") + jobLines)
        .joinToString(separator = "\n")
        .trim()
}
