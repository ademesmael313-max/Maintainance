package com.upkeep.app.core.notifications

import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TaskRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Workers are created by WorkManager, not by Hilt, so they reach the graph through an entry
 * point. This keeps the dependency list in one place and avoids a second Hilt integration.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun taskRepository(): TaskRepository
    fun itemRepository(): ItemRepository
    fun settingsRepository(): SettingsRepository
}
