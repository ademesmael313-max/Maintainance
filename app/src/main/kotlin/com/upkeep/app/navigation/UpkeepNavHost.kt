package com.upkeep.app.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.upkeep.app.core.design.motion.ProvideMotionScopes
import com.upkeep.app.core.design.theme.LocalReduceMotion
import com.upkeep.app.core.design.theme.UpkeepMotion
import com.upkeep.app.feature.batch.BatchScreen
import com.upkeep.app.feature.breakmode.BreakModeScreen
import com.upkeep.app.feature.backup.BackupScreen
import com.upkeep.app.feature.costs.CostScreen
import com.upkeep.app.feature.report.ReportScreen
import com.upkeep.app.feature.unlock.UnlockScreen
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

/**
 * The navigation graph, wrapped in the shared-element host.
 *
 * Transitions are deliberately small: a destination arrives from a fraction of the width with a
 * fade, so it reads as "this came from the list" without a full-screen slide that fights the
 * back gesture. Everything is gated on [LocalReduceMotion] — with movement reduced, the same
 * destinations cross-fade and nothing slides.
 *
 * A shared element is only possible because every destination is inside [SharedTransitionLayout]
 * and every destination is handed that scope plus its own [androidx.compose.animation.AnimatedContentScope]
 * through [ProvideMotionScopes]. Screens that do not use it pay nothing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun UpkeepNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current

    val enter = if (reduceMotion) {
        fadeIn(animationSpec = tween(durationMillis = UpkeepMotion.DurationStandard))
    } else {
        fadeIn(animationSpec = tween(durationMillis = UpkeepMotion.DurationQuick)) +
            slideInHorizontally(
                animationSpec = tween(durationMillis = UpkeepMotion.DurationStandard),
            ) { fullWidth -> fullWidth / 8 }
    }

    val exit = fadeOut(
        animationSpec = tween(durationMillis = UpkeepMotion.DurationQuick),
    )

    val popEnter = if (reduceMotion) {
        fadeIn(animationSpec = tween(durationMillis = UpkeepMotion.DurationStandard))
    } else {
        fadeIn(animationSpec = tween(durationMillis = UpkeepMotion.DurationQuick)) +
            slideInHorizontally(
                animationSpec = tween(durationMillis = UpkeepMotion.DurationStandard),
            ) { fullWidth -> -fullWidth / 8 }
    }

    val popExit = if (reduceMotion) {
        fadeOut(animationSpec = tween(durationMillis = UpkeepMotion.DurationStandard))
    } else {
        fadeOut(animationSpec = tween(durationMillis = UpkeepMotion.DurationQuick)) +
            slideOutHorizontally(
                animationSpec = tween(durationMillis = UpkeepMotion.DurationStandard),
            ) { fullWidth -> fullWidth / 8 }
    }

    val openSettings: () -> Unit = { navController.navigate(SettingsRoute) }
    val back: () -> Unit = { navController.popBackStack() }
    val openSearch: () -> Unit = { navController.navigate(SearchRoute) }
    val openDocument: (Long) -> Unit = { documentId ->
        navController.navigate(DocumentViewerRoute(documentId))
    }

    SharedTransitionLayout(modifier = modifier) {
        NavHost(
            navController = navController,
            startDestination = TimelineRoute,
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            composable<TimelineRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    TimelineScreen(
                        onOpenSettings = openSettings,
                        onAddTask = { navController.navigate(TaskEditorRoute()) },
                        onOpenTask = { taskId -> navController.navigate(TaskEditorRoute(taskId)) },
                        onOpenBatch = { navController.navigate(BatchRoute) },
                    )
                }
            }
            composable<HomeRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    HomeScreen(
                        onOpenSettings = openSettings,
                        onAddItem = { navController.navigate(ItemEditorRoute()) },
                        onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
                        onSearch = openSearch,
                    )
                }
            }
            composable<VaultRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    VaultScreen(
                        onOpenSettings = openSettings,
                        onOpenDocument = openDocument,
                        onAddDocument = { navController.navigate(DocumentEditorRoute()) },
                        onSearch = openSearch,
                    )
                }
            }
            composable<SettingsRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    SettingsScreen(
                        onBack = back,
                        onOpenCosts = { navController.navigate(CostsRoute) },
                        onOpenReport = { navController.navigate(ReportRoute) },
                        onOpenUnlock = { navController.navigate(UnlockRoute) },
                        onOpenBackup = { navController.navigate(BackupRoute) },
                    )
                }
            }
            composable<ItemDetailRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    ItemDetailScreen(
                        onBack = back,
                        onEditItem = { itemId ->
                            navController.navigate(ItemEditorRoute(itemId = itemId))
                        },
                        onAddTask = { itemId ->
                            navController.navigate(TaskEditorRoute(itemId = itemId))
                        },
                        onEditTask = { taskId ->
                            navController.navigate(TaskEditorRoute(taskId = taskId))
                        },
                        onOpenDocument = openDocument,
                        onAddDocument = { itemId ->
                            navController.navigate(DocumentEditorRoute(itemId = itemId))
                        },
                        onOpenBreakMode = { itemId ->
                            navController.navigate(BreakModeRoute(itemId = itemId))
                        },
                    )
                }
            }
            composable<BackupRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    BackupScreen(onBack = back)
                }
            }
            composable<UnlockRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    UnlockScreen(onBack = back)
                }
            }
            composable<ReportRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    ReportScreen(onBack = back)
                }
            }
            composable<BatchRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    BatchScreen(
                        onBack = back,
                        onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
                    )
                }
            }
            composable<CostsRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    CostScreen(
                        onBack = back,
                        onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
                    )
                }
            }
            composable<BreakModeRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    BreakModeScreen(
                        onBack = back,
                        onEditItem = { itemId ->
                            navController.navigate(ItemEditorRoute(itemId = itemId))
                        },
                        onAddDocument = { itemId ->
                            navController.navigate(DocumentEditorRoute(itemId = itemId))
                        },
                        onOpenDocument = openDocument,
                    )
                }
            }
            composable<DocumentEditorRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    DocumentEditorScreen(
                        onBack = back,
                        onSaved = { documentId ->
                            // Back where the document came from (the vault, or the thing it
                            // belongs to), then straight into the viewer so the save has a
                            // visible result.
                            back()
                            navController.navigate(DocumentViewerRoute(documentId))
                        },
                    )
                }
            }
            composable<DocumentViewerRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    DocumentViewerScreen(
                        onBack = back,
                        onOpenItem = { itemId ->
                            navController.navigate(ItemDetailRoute(itemId))
                        },
                    )
                }
            }
            composable<SearchRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    SearchScreen(
                        onBack = back,
                        onOpenItem = { itemId -> navController.navigate(ItemDetailRoute(itemId)) },
                        onOpenTask = { taskId ->
                            navController.navigate(TaskEditorRoute(taskId))
                        },
                        onOpenDocument = openDocument,
                    )
                }
            }
            composable<ItemEditorRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    // The editor reads itemId and roomId from its SavedStateHandle via the VM.
                    ItemEditorScreen(
                        onBack = back,
                        onSaved = { savedId, wasNew ->
                            // A new item is worth showing straight away; an edit returns where
                            // you were.
                            navController.popBackStack()
                            if (wasNew) navController.navigate(ItemDetailRoute(savedId))
                        },
                        onDeleted = back,
                    )
                }
            }
            composable<TaskEditorRoute> {
                val animatedScope = this
                ProvideMotionScopes(this@SharedTransitionLayout, animatedScope) {
                    TaskEditorScreen(
                        onBack = back,
                        onFinished = back,
                    )
                }
            }
        }
    }
}
