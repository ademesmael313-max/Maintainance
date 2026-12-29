package com.upkeep.app.core.widget

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pushes a fresh render to every placed widget.
 *
 * Called after a task changes and at app start; the launcher's own update period covers the
 * rest (a date label that has gone stale overnight). Failures are swallowed on purpose — a
 * widget that cannot be updated must never fail the write that caused it.
 */
@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    suspend fun refresh() {
        runCatching { NextTasksWidget().updateAll(context) }
    }
}
