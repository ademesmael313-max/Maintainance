package com.upkeep.app.core.widget

import android.content.Context
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.di.CoreEntryPoint
import dagger.hilt.EntryPointAccessors
import java.time.LocalDate

/**
 * Reads what the widget shows, once per render.
 *
 * The widget is drawn by the launcher's process, outside this app's Hilt graph, so the
 * dependency comes through the same `CoreEntryPoint` the workers use. A failure returns an empty
 * snapshot rather than an exception: a home screen with "nothing due" is recoverable, a widget
 * that crashes the launcher's binding is not.
 */
internal object WidgetTasks {

    const val LIMIT = 3

    suspend fun snapshot(context: Context): WidgetSnapshot {
        val today = LocalDate.now()
        val tasks = runCatching {
            EntryPointAccessors.fromApplication(context, CoreEntryPoint::class.java)
                .taskRepository()
                .getNextTasks(LIMIT)
        }.getOrDefault(emptyList<TaskEntity>())

        return WidgetSnapshot(today = today, tasks = tasks)
    }
}
