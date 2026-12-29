package com.upkeep.app.core.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.upkeep.app.core.data.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** What the schedule depends on. Kept tiny so a settings emission only reschedules on change. */
private data class ReminderPlan(val enabled: Boolean, val hour: Int, val minute: Int)

/**
 * One periodic job, at the time the user chose. WorkManager owns persistence, so the schedule
 * survives a reboot and a process death without a boot receiver.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) {

    /** Follows the settings for the life of the process: on, off, or a different time. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            settingsRepository.settings
                .map { settings ->
                    ReminderPlan(
                        enabled = settings.remindersEnabled,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute,
                    )
                }
                .distinctUntilChanged()
                .collect { plan -> apply(plan) }
        }
    }

    private fun apply(plan: ReminderPlan) {
        val workManager = WorkManager.getInstance(context)
        if (!plan.enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val initialDelayMinutes = nextReminderDelayMinutes(
            now = LocalDateTime.now(),
            hour = plan.hour,
            minute = plan.minute,
        )
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()

        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    companion object {
        const val WORK_NAME = "upkeep-daily-reminder"
        const val TAG = "reminder"
    }
}
