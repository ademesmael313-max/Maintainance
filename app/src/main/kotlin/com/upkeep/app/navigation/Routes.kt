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

/** The one quick action still waiting for its phase: the document scanner. */
@Serializable
data class PlaceholderRoute(val kind: PlaceholderKind)

@Serializable
enum class PlaceholderKind {
    SCAN_RECEIPT,
}
