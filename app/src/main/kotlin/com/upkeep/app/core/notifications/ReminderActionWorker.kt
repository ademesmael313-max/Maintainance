package com.upkeep.app.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.upkeep.app.core.model.timeline.SnoozeOption
import com.upkeep.app.core.model.timeline.snoozeTarget
import com.upkeep.app.core.di.CoreEntryPoint
import dagger.hilt.EntryPointAccessors
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

/**
 * Performs Done or Snooze on behalf of a notification action. Enqueued by
 * [ReminderActionReceiver], so it runs whether or not the app is open.
 */
class ReminderActionWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong(KEY_TASK_ID, 0L)
        val action = inputData.getString(KEY_ACTION) ?: return Result.success()
        if (taskId == 0L) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            CoreEntryPoint::class.java,
        )
        val repository = entryPoint.taskRepository()

        return try {
            when (action) {
                UpkeepNotifications.ACTION_DONE -> repository.completeTask(
                    taskId = taskId,
                    completedOn = LocalDate.now(),
                )

                UpkeepNotifications.ACTION_SNOOZE -> repository.snoozeTask(
                    taskId = taskId,
                    until = snoozeTarget(
                        dueDate = repository.getTask(taskId)?.nextDueDate ?: LocalDate.now(),
                        today = LocalDate.now(),
                        option = SnoozeOption.TOMORROW,
                    ),
                )

                else -> Unit
            }
            Result.success()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_ACTION = "action"
        const val KEY_TASK_ID = "taskId"
        const val KEY_NOTIFICATION_ID = "notificationId"
    }
}
