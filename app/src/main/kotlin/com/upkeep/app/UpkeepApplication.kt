package com.upkeep.app

import android.app.Application
import com.upkeep.app.core.di.CoreEntryPoint
import com.upkeep.app.core.notifications.ReminderScheduler
import com.upkeep.app.core.notifications.UpkeepNotifications
import com.upkeep.app.core.widget.WidgetUpdater
import dagger.hilt.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class UpkeepApplication : Application() {

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    /**
     * Lives as long as the process, which is what the reminder schedule should follow.
     */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Channels first: on Android 8 the channel decides how a notification behaves, and on
        // 13 the permission dialog is more meaningful once the user can see what it is for.
        UpkeepNotifications.createChannels(this)
        reminderScheduler.start(applicationScope)

        // A freshly placed widget must not wait for the launcher's next tick to fill in.
        applicationScope.launch { widgetUpdater.refresh() }

        // Housekeeping, off the main thread and never in the way: rebuild the search index if
        // it is empty, then delete files no row refers to (the leftovers of a crash between a
        // copy and a save). Both are best effort; failing here must not stop the app.
        applicationScope.launch {
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    this@UpkeepApplication,
                    CoreEntryPoint::class.java,
                )
                entryPoint.documentRepository().runMaintenance()
            }
        }
    }
}
