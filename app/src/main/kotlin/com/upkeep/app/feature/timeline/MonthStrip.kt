package com.upkeep.app.feature.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.upkeep.app.R
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.timeline.TimelineMonth
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * The month strip. One chip per month in the 90 day window, with up to three dots standing in
 * for how much is due — a density glance, not a second list.
 *
 * The selected chip follows the list (the screen derives it from the first visible row) and
 * tapping a chip scrolls the list to that month, so the two can never disagree.
 *
 * [compression] is 0 when the list is at rest and 1 once the user has scrolled a screenful: the
 * strip squeezes towards its top-left corner, giving the list room without re-measuring anything
 * and without a layout pass per frame. Reduced motion keeps it at full size, because shrinking
 * is still movement even when it is not a transition.
 */
@Composable
fun MonthStrip(
    months: List<TimelineMonth>,
    selected: YearMonth?,
    onSelect: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    compression: Float = 0f,
) {
    val locale = Locale.getDefault()
    val reduceMotion = LocalReduceMotion.current
    val squeeze = if (reduceMotion) 0f else compression.coerceIn(0f, 1f)

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                // Anchored at the start so the chips slide up under the health card rather
                // than shrinking towards their own middle.
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = 1f - 0.04f * squeeze
                scaleY = 1f - 0.14f * squeeze
                alpha = 1f - 0.3f * squeeze
            },
        contentPadding = PaddingValues(horizontal = UpkeepSpacing.lg),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
    ) {
        items(items = months, key = { month -> month.month.toString() }) { month ->
            MonthChip(
                month = month,
                selected = month.month == selected,
                locale = locale,
                onClick = { onSelect(month.month) },
            )
        }
    }
}

@Composable
private fun MonthChip(
    month: TimelineMonth,
    selected: Boolean,
    locale: Locale,
    onClick: () -> Unit,
) {
    val label = month.month.month.getDisplayName(TextStyle.SHORT, locale)
    val dots = when {
        month.taskCount == 0 -> 0
        month.taskCount <= 2 -> 1
        month.taskCount <= 5 -> 2
        else -> 3
    }
    val description = pluralStringResource(
        R.plurals.cd_month_tasks,
        month.taskCount,
        label,
        month.taskCount,
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier
            .widthIn(min = 68.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = UpkeepSpacing.md, vertical = UpkeepSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
            Box(
                modifier = Modifier.height(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(dots) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        )
                    }
                }
            }
        }
    }
}
