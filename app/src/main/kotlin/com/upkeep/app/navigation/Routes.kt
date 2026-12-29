package com.upkeep.app.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes. Arguments become constructor properties, so the
 * compiler checks every link between screens. A zero id means "new" rather than null, which
 * keeps every argument a non-null primitive.
 */

@Serializable
data object TimelineRoute

@Serializable
data object HomeRoute

@Serializable
data object VaultRoute

@Serializable
data object SettingsRoute

@Serializable
data class ItemDetailRoute(val itemId: Long)

/** Add an item (itemId 0) or edit one; [roomId] preselects a room for a new item. */
@Serializable
data class ItemEditorRoute(val itemId: Long = 0L, val roomId: Long = 0L)

/** Add a task (taskId 0) or edit one; [itemId] links a new task to an item. */
@Serializable
data class TaskEditorRoute(val taskId: Long = 0L, val itemId: Long = 0L)

/** Add a document (documentId 0) or edit one; [itemId] preselects the thing it belongs to. */
@Serializable
data class DocumentEditorRoute(val documentId: Long = 0L, val itemId: Long = 0L)

/** One document, full screen and zoomable. */
@Serializable
data class DocumentViewerRoute(val documentId: Long)

/** Backup and restore through the system file picker. */
@Serializable
data object BackupRoute

/** The one-time unlock, with Restore. */
@Serializable
data object UnlockRoute

/** Choose what goes into the PDF handover report. */
@Serializable
data object ReportRoute

/** The next seven days of work, with one combined parts list. */
@Serializable
data object BatchRoute

/** What upkeep has cost, by year and by thing. */
@Serializable
data object CostsRoute

/** One appliance and everything a technician would ask for. */
@Serializable
data class BreakModeRoute(val itemId: Long)

/** Search across items, tasks and documents. */
@Serializable
data object SearchRoute
