package com.upkeep.app.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe Navigation Compose routes. Arguments are added as constructor properties. */

@Serializable
data object TimelineRoute

@Serializable
data object HomeRoute

@Serializable
data object VaultRoute

@Serializable
data object SettingsRoute
