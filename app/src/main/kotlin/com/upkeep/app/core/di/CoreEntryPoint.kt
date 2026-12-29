package com.upkeep.app.core.di

import com.upkeep.app.core.data.DocumentRepository
import com.upkeep.app.core.data.ItemRepository
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.data.TaskRepository
import com.upkeep.app.core.widget.WidgetUpdater
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * The graph, for code the framework creates rather than Hilt: WorkManager's workers and the
 * application's own startup maintenance.
 *
 * Keeping the list in one place means a worker cannot grow a dependency on a screen, and there is
 * still exactly one Hilt integration.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CoreEntryPoint {
    fun taskRepository(): TaskRepository
    fun itemRepository(): ItemRepository
    fun settingsRepository(): SettingsRepository
    fun documentRepository(): DocumentRepository

    /** The home-screen widget, refreshed from code the framework creates. */
    fun widgetUpdater(): WidgetUpdater
}
