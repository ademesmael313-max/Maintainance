package com.upkeep.app.core.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.GlanceTheme
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.upkeep.app.MainActivity
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.timeline.DueBand
import com.upkeep.app.core.model.timeline.DueBands
import java.time.LocalDate

/** What the widget draws: the day it was rendered for, and the rows it was given. */
data class WidgetSnapshot(
    val today: LocalDate,
    val tasks: List<TaskEntity>,
)

/**
 * The next three things due, on the home screen.
 *
 * The widget is a read of the same `tasks` table the Timeline reads — no cache, no second copy of
 * the truth, nothing to keep in sync. It is refreshed after every task write (see
 * [WidgetUpdater]) and by the launcher's own half-hourly tick so the "Today" label does not
 * survive midnight.
 *
 * Tapping it opens the app; there is deliberately no "Done" button, because a task completion
 * writes a service log and may carry a cost, and that is a decision for a screen with Undo.
 */
class NextTasksWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 110.dp),
            DpSize(260.dp, 110.dp),
            DpSize(260.dp, 180.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetTasks.snapshot(context)

        provideContent {
            GlanceTheme {
                WidgetContent(snapshot)
            }
        }
    }
}

@Composable
private fun WidgetContent(snapshot: WidgetSnapshot) {
    val context = LocalContext.current

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Text(
            text = context.getString(R.string.widget_title),
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (snapshot.tasks.isEmpty()) {
            Text(
                text = context.getString(R.string.widget_empty),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
                maxLines = 2,
            )
        } else {
            snapshot.tasks.forEach { task ->
                TaskRow(task = task, today = snapshot.today)
            }
        }
    }
}

@Composable
private fun TaskRow(task: TaskEntity, today: LocalDate) {
    val context = LocalContext.current
    val band = DueBands.of(task.nextDueDate, today)

    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A dot rather than colour on the text: a late row must still read correctly in
        // greyscale and to a screen reader that only gets the words.
        if (band == DueBand.OVERDUE) {
            Spacer(
                modifier = GlanceModifier
                    .size(6.dp)
                    .background(GlanceTheme.colors.error),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
        }

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
            Text(
                text = dueLabel(band, task.nextDueDate, today),
                style = TextStyle(
                    color = if (band == DueBand.OVERDUE) {
                        GlanceTheme.colors.error
                    } else {
                        GlanceTheme.colors.onSurfaceVariant
                    },
                    fontSize = 11.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

/** The words for a band. Plural resources cannot be reached from a composable's argument list. */
internal fun Context.dueLabel(band: DueBand, due: LocalDate, today: LocalDate): String = when (band) {
    DueBand.OVERDUE -> resources.getQuantityString(
        R.plurals.widget_days_late,
        DueBands.daysLate(due, today).toInt(),
        DueBands.daysLate(due, today).toInt(),
    )

    DueBand.TODAY -> getString(R.string.widget_due_today)
    DueBand.TOMORROW -> getString(R.string.widget_due_tomorrow)
    DueBand.LATER -> formatDate(due)
}
