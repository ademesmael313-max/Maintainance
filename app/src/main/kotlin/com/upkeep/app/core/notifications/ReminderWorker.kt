package com.upkeep.app.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.model.UserSettings
import com.upkeep.app.core.di.CoreEntryPoint
import dagger.hilt.EntryPointAccessors
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * The daily nudge. One notification for everything that is due, plus the two warranty warnings
 * — and nothing at all when the user has switched reminders off or the app may not post, so a
 * denied permission simply means a quiet app rather than a failing job.
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!UpkeepNotifications.canPost(context)) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(
            context,
            CoreEntryPoint::class.java,
        )
        val settingsRepository = entryPoint.settingsRepository()

        // The widget shows dates, so it has to be re-rendered even on a quiet day: otherwise
        // "Tomorrow" stays on screen after the day it described.
        entryPoint.widgetUpdater().refresh()

        return try {
            val settings = settingsRepository.settings.first()
            if (!settings.remindersEnabled) return Result.success()

            val today = LocalDate.now()
            val due = entryPoint.taskRepository().getTimelineUntil(today)
            if (due.isEmpty()) {
                // Nothing due today: clear yesterday's nudge so it cannot look current.
                UpkeepNotifications.cancelDueTasks(context)
            } else {
                UpkeepNotifications.showDueTasks(context, due, today)
            }

            notifyWarranties(
                context = context,
                items = entryPoint.itemRepository(),
                settingsRepository = settingsRepository,
                settings = settings,
                today = today,
            )
            Result.success()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.retry()
        }
    }

    /**
     * A warranty warning is posted once per item per threshold. The marker lives in DataStore
     * rather than the database: it is a fact about notifications, not about the user's data,
     * and it must not need a migration.
     */
    private suspend fun notifyWarranties(
        context: Context,
        items: ItemRepository,
        settingsRepository: SettingsRepository,
        settings: UserSettings,
        today: LocalDate,
    ) {
        val alreadyNotified = settings.warrantyNotifiedKeys
        val newlyNotified = mutableSetOf<String>()

        WARRANTY_THRESHOLDS.forEach { daysLeft ->
            val endDate = today.plusDays(daysLeft.toLong())
            items.getByWarrantyEnd(endDate).forEach { item ->
                val key = "${item.id}:$daysLeft"
                if (key in alreadyNotified) return@forEach
                UpkeepNotifications.showWarrantyAlert(
                    context = context,
                    itemId = item.id,
                    itemName = item.name,
                    warrantyEnd = endDate,
                    daysLeft = daysLeft,
                )
                newlyNotified += key
            }
        }

        if (newlyNotified.isNotEmpty()) {
            settingsRepository.addWarrantyNotified(newlyNotified)
        }
    }

    companion object {
        val WARRANTY_THRESHOLDS: List<Int> = listOf(60, 14)
    }
}
