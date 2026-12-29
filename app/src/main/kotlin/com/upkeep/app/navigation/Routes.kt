package com.upkeep.app.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes. Arguments become constructor properties, so the
 * compiler checks every link between screens.
 */

@Serializable
data object TimelineRoute

@Serializable
data object HomeRoute

@Serializable
data object VaultRoute

@Serializable
data object SettingsRoute

/** Item detail. The real screen arrives in phase 2; the route already carries the id. */
@Serializable
data class ItemDetailRoute(val itemId: Long)

/** One of the three quick actions from the central button, until its real flow lands. */
@Serializable
data class PlaceholderRoute(val kind: PlaceholderKind)

@Serializable
enum class PlaceholderKind {
    SCAN_RECEIPT,
    ADD_ITEM,
    ADD_TASK,
}
