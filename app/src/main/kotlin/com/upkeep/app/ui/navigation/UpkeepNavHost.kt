package com.upkeep.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.upkeep.app.feature.home.HomeScreen
import com.upkeep.app.feature.settings.SettingsScreen
import com.upkeep.app.feature.timeline.TimelineScreen
import com.upkeep.app.feature.vault.VaultScreen

@Composable
fun UpkeepNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TimelineRoute,
        modifier = modifier,
    ) {
        composable<TimelineRoute> {
            TimelineScreen(onOpenSettings = { navController.navigate(SettingsRoute) })
        }
        composable<HomeRoute> {
            HomeScreen(onOpenSettings = { navController.navigate(SettingsRoute) })
        }
        composable<VaultRoute> {
            VaultScreen(onOpenSettings = { navController.navigate(SettingsRoute) })
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
