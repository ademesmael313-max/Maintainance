package com.upkeep.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.upkeep.app.R
import com.upkeep.app.core.model.timeline.TimelineTask
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Every notification Upkeep posts, in one place.
 *
 * Two channels: one daily nudge and one warranty alert, so a user who finds the nudge noisy can
 * turn it off without losing the warning that a warranty is about to expire.
 */
object UpkeepNotifications {

    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_WARRANTY = "warranty"

    const val ACTION_DONE = "com.upkeep.app.action.DONE"
    const val ACTION_SNOOZE = "com.upkeep.app.action.SNOOZE"

    const val EXTRA_TASK_ID = "com.upkeep.app.extra.TASK_ID"
    const val EXTRA_NOTIFICATION_ID = "com.upkeep.app.extra.NOTIFICATION_ID"

    /** One id for the daily nudge, so a second run replaces the first instead of stacking. */
    const val DUE_NOTIFICATION_ID = 4100
    private const val WARRANTY_BASE_ID = 5200
    private const val OPEN_REQUEST_CODE = 1

    /** The in-app deep link, matched by MainActivity's intent filter (`upkeep://timeline`). */
    const val DEEP_LINK_TIMELINE = "upkeep://timeline"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.notification_channel_reminders),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_reminders_description)
        }

        val warranty = NotificationChannel(
            CHANNEL_WARRANTY,
            context.getString(R.string.notification_channel_warranty),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_warranty_description)
        }

        manager.createNotificationChannels(listOf(reminders, warranty))
    }

    /** True when the app may actually post: the runtime permission and the system switch. */
    fun hasPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun canPost(context: Context): Boolean =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * One notification for everything that is due, naming the most urgent task. The Done and
     * Snooze actions apply to that task — marking work you cannot see would be a trap — and the
     * body says how many others are waiting.
     */
    fun showDueTasks(context: Context, dueTasks: List<TimelineTask>, today: LocalDate = LocalDate.now()) {
        if (dueTasks.isEmpty() || !canPost(context)) return

        val mostUrgent = dueTasks.first()
        val title = if (dueTasks.size == 1) {
            context.getString(R.string.notification_due_title_one)
        } else {
            context.resources.getQuantityString(
                R.plurals.notification_due_title_many,
                dueTasks.size,
                dueTasks.size,
            )
        }

        val headline = describe(context, mostUrgent, today)
        val body = if (dueTasks.size > 1) {
            context.getString(R.string.notification_due_body_more, headline, dueTasks.size - 1)
        } else {
            headline
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openTimelineIntent(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(
                0,
                context.getString(R.string.notification_action_done),
                taskActionIntent(context, ACTION_DONE, mostUrgent.id, DUE_NOTIFICATION_ID),
            )
            .addAction(
                0,
                context.getString(R.string.notification_action_snooze),
                taskActionIntent(context, ACTION_SNOOZE, mostUrgent.id, DUE_NOTIFICATION_ID),
            )
            .build()

        notifySafely(context, DUE_NOTIFICATION_ID, notification)
    }

    /** "12 days left" / "ends today" / "3 days overdue", with the task and its item. */
    private fun describe(context: Context, task: TimelineTask, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(task.dueDate, today)
        val whenText = when {
            days > 0L -> context.resources.getQuantityString(
                R.plurals.notification_overdue_by,
                days.toInt(),
                days.toInt(),
            )

            days == 0L -> context.getString(R.string.notification_due_today)
            else -> context.resources.getQuantityString(
                R.plurals.notification_due_in,
                (-days).toInt(),
                (-days).toInt(),
            )
        }
        return task.itemName?.let { item ->
            context.getString(R.string.notification_task_with_item, task.title, item) + " · " + whenText
        } ?: (task.title + " · " + whenText)
    }

    fun showWarrantyAlert(
        context: Context,
        itemId: Long,
        itemName: String,
        warrantyEnd: LocalDate,
        daysLeft: Int,
    ) {
        if (!canPost(context)) return

        val text = if (daysLeft <= 0) {
            context.getString(R.string.notification_warranty_ended, itemName)
        } else {
            context.resources.getQuantityString(
                R.plurals.notification_warranty_left,
                daysLeft,
                itemName,
                daysLeft,
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_WARRANTY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_warranty_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openTimelineIntent(context))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()

        notifySafely(context, warrantyNotificationId(itemId, daysLeft), notification)
    }

    fun cancelDueTasks(context: Context) {
        NotificationManagerCompat.from(context).cancel(DUE_NOTIFICATION_ID)
    }

    private fun warrantyNotificationId(itemId: Long, daysLeft: Int): Int =
        WARRANTY_BASE_ID + (itemId % 700).toInt() * 2 + if (daysLeft <= 14) 1 else 0

    private fun notifySafely(context: Context, id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (error: SecurityException) {
            // Permission was revoked between the check and the post. Nothing to do: the app
            // works without notifications, and the next run will check again.
        }
    }

    /** Opens the Timeline through the manifest filter, so no Activity class is referenced here. */
    private fun openTimelineIntent(context: Context): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DEEP_LINK_TIMELINE)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            OPEN_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Actions go to a receiver that enqueues work, so Done and Snooze still land when the
     * process is dead: WorkManager brings the write back after a restart.
     */
    private fun taskActionIntent(
        context: Context,
        action: String,
        taskId: Long,
        notificationId: Int,
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val requestCode = (action.hashCode() * 31) + taskId.toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
