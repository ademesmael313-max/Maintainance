package com.upkeep.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.upkeep.app.feature.home.HomeScreen
import com.upkeep.app.feature.item.ItemDetailScreen
import com.upkeep.app.feature.placeholder.PlaceholderScreen
import com.upkeep.app.feature.settings.SettingsScreen
import com.upkeep.app.feature.timeline.TimelineScreen
import com.upkeep.app.feature.vault.VaultScreen

@Composable
fun UpkeepNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val openSettings: () -> Unit = { navController.navigate(SettingsRoute) }
    val openPlaceholder: (PlaceholderKind) -> Unit = { kind ->
        navController.navigate(PlaceholderRoute(kind))
    }
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(
        navController = navController,
        startDestination = TimelineRoute,
        modifier = modifier,
    ) {
        composable<TimelineRoute> {
            TimelineScreen(
                onOpenSettings = openSettings,
                onAddTask = { openPlaceholder(PlaceholderKind.ADD_TASK) },
            )
        }
        composable<HomeRoute> {
            HomeScreen(
                onOpenSettings = openSettings,
                onAddItem = { openPlaceholder(PlaceholderKind.ADD_ITEM) },
                onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
            )
        }
        composable<VaultRoute> {
            VaultScreen(
                onOpenSettings = openSettings,
                onScanReceipt = { openPlaceholder(PlaceholderKind.SCAN_RECEIPT) },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = back)
        }
        composable<PlaceholderRoute> { backStackEntry ->
            PlaceholderScreen(
                kind = backStackEntry.toRoute<PlaceholderRoute>().kind,
                onBack = back,
            )
        }
        composable<ItemDetailRoute> {
            ItemDetailScreen(onBack = back)
        }
    }
}
