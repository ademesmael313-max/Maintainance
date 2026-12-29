package com.upkeep.app.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import com.upkeep.app.R
import com.upkeep.app.core.design.icon.UpkeepIcons

/** The three destinations of the navigation suite. Order is display order. */
enum class UpkeepDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Timeline(route = TimelineRoute, labelRes = R.string.destination_timeline, icon = UpkeepIcons.Timeline),
    Home(route = HomeRoute, labelRes = R.string.destination_home, icon = UpkeepIcons.Home),
    Vault(route = VaultRoute, labelRes = R.string.destination_vault, icon = UpkeepIcons.Vault),
}

/** True when [this] destination (or a child of it) belongs to [destination]. */
fun NavDestination?.matches(destination: UpkeepDestination): Boolean {
    val current = this ?: return false
    return current.hierarchy.any { it.hasRoute(destination.route::class) }
}
