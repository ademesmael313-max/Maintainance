package com.upkeep.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.upkeep.app.feature.home.HomeScreen
import com.upkeep.app.feature.item.ItemDetailScreen
import com.upkeep.app.feature.item.ItemEditorScreen
import com.upkeep.app.feature.placeholder.PlaceholderScreen
import com.upkeep.app.feature.settings.SettingsScreen
import com.upkeep.app.feature.task.TaskEditorScreen
import com.upkeep.app.feature.timeline.TimelineScreen
import com.upkeep.app.feature.vault.VaultScreen

@Composable
fun UpkeepNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val openSettings: () -> Unit = { navController.navigate(SettingsRoute) }
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(
        navController = navController,
        startDestination = TimelineRoute,
        modifier = modifier,
    ) {
        composable<TimelineRoute> {
            TimelineScreen(
                onOpenSettings = openSettings,
                onAddTask = { navController.navigate(TaskEditorRoute()) },
                onOpenTask = { taskId -> navController.navigate(TaskEditorRoute(taskId)) },
            )
        }
        composable<HomeRoute> {
            HomeScreen(
                onOpenSettings = openSettings,
                onAddItem = { navController.navigate(ItemEditorRoute()) },
                onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
            )
        }
        composable<VaultRoute> {
            VaultScreen(
                onOpenSettings = openSettings,
                onScanReceipt = {
                    navController.navigate(PlaceholderRoute(PlaceholderKind.SCAN_RECEIPT))
                },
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
            ItemDetailScreen(
                onBack = back,
                onEditItem = { itemId -> navController.navigate(ItemEditorRoute(itemId = itemId)) },
                onAddTask = { itemId -> navController.navigate(TaskEditorRoute(itemId = itemId)) },
                onEditTask = { taskId -> navController.navigate(TaskEditorRoute(taskId = taskId)) },
            )
        }
        composable<ItemEditorRoute> {
            // The editor reads itemId and roomId from its SavedStateHandle via the VM.
            ItemEditorScreen(
                onBack = back,
                onSaved = { savedId, wasNew ->
                    // A new item is worth showing straight away; an edit returns where you were.
                    navController.popBackStack()
                    if (wasNew) navController.navigate(ItemDetailRoute(savedId))
                },
                onDeleted = back,
            )
        }
        composable<TaskEditorRoute> {
            TaskEditorScreen(
                onBack = back,
                onFinished = back,
            )
        }
    }
}
