package com.upkeep.app

import android.app.Application
import com.upkeep.app.core.notifications.ReminderScheduler
import com.upkeep.app.core.notifications.UpkeepNotifications
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@HiltAndroidApp
class UpkeepApplication : Application() {

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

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
    }
}
