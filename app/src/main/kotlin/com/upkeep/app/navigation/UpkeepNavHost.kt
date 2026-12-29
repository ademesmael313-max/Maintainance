package com.upkeep.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.upkeep.app.feature.document.DocumentEditorScreen
import com.upkeep.app.feature.document.DocumentViewerScreen
import com.upkeep.app.feature.home.HomeScreen
import com.upkeep.app.feature.item.ItemDetailScreen
import com.upkeep.app.feature.item.ItemEditorScreen
import com.upkeep.app.feature.search.SearchScreen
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
    val openSearch: () -> Unit = { navController.navigate(SearchRoute) }
    val openDocument: (Long) -> Unit = { documentId ->
        navController.navigate(DocumentViewerRoute(documentId))
    }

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
                onSearch = openSearch,
            )
        }
        composable<VaultRoute> {
            VaultScreen(
                onOpenSettings = openSettings,
                onOpenDocument = openDocument,
                onAddDocument = { navController.navigate(DocumentEditorRoute()) },
                onSearch = openSearch,
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = back)
        }
        composable<ItemDetailRoute> {
            ItemDetailScreen(
                onBack = back,
                onEditItem = { itemId -> navController.navigate(ItemEditorRoute(itemId = itemId)) },
                onAddTask = { itemId -> navController.navigate(TaskEditorRoute(itemId = itemId)) },
                onEditTask = { taskId -> navController.navigate(TaskEditorRoute(taskId = taskId)) },
                onOpenDocument = openDocument,
                onAddDocument = { itemId ->
                    navController.navigate(DocumentEditorRoute(itemId = itemId))
                },
            )
        }
        composable<DocumentEditorRoute> {
            DocumentEditorScreen(
                onBack = back,
                onSaved = { documentId ->
                    // Back where the document came from (the vault, or the thing it belongs to),
                    // then straight into the viewer so the save has a visible result.
                    back()
                    navController.navigate(DocumentViewerRoute(documentId))
                },
            )
        }
        composable<DocumentViewerRoute> {
            DocumentViewerScreen(
                onBack = back,
                onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
            )
        }
        composable<SearchRoute> {
            SearchScreen(
                onBack = back,
                onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
                onOpenTask = { taskId -> navController.navigate(TaskEditorRoute(taskId)) },
                onOpenDocument = openDocument,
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
