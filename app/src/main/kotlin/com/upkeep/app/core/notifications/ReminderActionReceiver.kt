package com.upkeep.app.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

/**
 * The handler behind Done and Snooze on a notification.
 *
 * It does no work itself: a broadcast has seconds to live, and the app may be closed, so it
 * hands the write to WorkManager. If the process dies mid-flight, WorkManager runs the write
 * again afterwards, which is why the actions work with the app closed.
 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != UpkeepNotifications.ACTION_DONE && action != UpkeepNotifications.ACTION_SNOOZE) {
            return
        }
        val taskId = intent.getLongExtra(UpkeepNotifications.EXTRA_TASK_ID, 0L)
        if (taskId == 0L) return
        val notificationId = intent.getIntExtra(
            UpkeepNotifications.EXTRA_NOTIFICATION_ID,
            UpkeepNotifications.DUE_NOTIFICATION_ID,
        )

        val request = OneTimeWorkRequestBuilder<ReminderActionWorker>()
            .setInputData(
                workDataOf(
                    ReminderActionWorker.KEY_ACTION to action,
                    ReminderActionWorker.KEY_TASK_ID to taskId,
                    ReminderActionWorker.KEY_NOTIFICATION_ID to notificationId,
                ),
            )
            .build()

        WorkManager.getInstance(context).enqueue(request)

        // The notification has served its purpose; the worker will post a fresh one if there is
        // still something due.
        UpkeepNotifications.cancelDueTasks(context)
    }
}
