package com.upkeep.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upkeep.app.core.design.component.FabAction
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepExpandableFab
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.navigation.ItemEditorRoute
import com.upkeep.app.navigation.PlaceholderKind
import com.upkeep.app.navigation.PlaceholderRoute
import com.upkeep.app.navigation.TaskEditorRoute
import com.upkeep.app.navigation.TimelineRoute
import com.upkeep.app.navigation.UpkeepDestination
import com.upkeep.app.navigation.UpkeepNavHost
import com.upkeep.app.navigation.matches

/**
 * The app shell: an adaptive navigation suite (bottom bar on phones, rail on tablets and
 * foldables) plus the central action button that expands into the three quick actions.
 *
 * The snackbar lives here, above the navigation suite, so Undo is reachable from any screen
 * and the app has exactly one place that speaks to the user after an action.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun UpkeepApp(
    openTimeline: Boolean = false,
    onTimelineOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val onTopLevelDestination = UpkeepDestination.entries.any { currentDestination.matches(it) }
    val snackbarHostState = remember { SnackbarHostState() }

    // A notification tap asks for the Timeline: pop back to it whatever screen was restored.
    LaunchedEffect(openTimeline) {
        if (openTimeline) {
            navController.navigate(TimelineRoute) {
                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                launchSingleTop = true
            }
            onTimelineOpened()
        }
    }

    val fabActions = listOf(
        FabAction(
            label = stringResource(R.string.action_scan_receipt),
            icon = UpkeepIcons.Scan,
            onClick = { navController.navigate(PlaceholderRoute(PlaceholderKind.SCAN_RECEIPT)) },
        ),
        FabAction(
            label = stringResource(R.string.action_add_item),
            icon = UpkeepIcons.Add,
            onClick = { navController.navigate(ItemEditorRoute()) },
        ),
        FabAction(
            label = stringResource(R.string.action_add_task),
            icon = UpkeepIcons.Clock,
            onClick = { navController.navigate(TaskEditorRoute()) },
        ),
    )

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            UpkeepDestination.entries.forEach { destination ->
                val selected = currentDestination.matches(destination)
                item(
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            navController.navigate(destination.route) {
                                // Keeps each tab's scroll position and form state alive across
                                // switches and configuration changes.
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = { Icon(imageVector = destination.icon, contentDescription = null) },
                    label = { Text(text = stringResource(destination.labelRes)) },
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
            Box(modifier = Modifier.fillMaxSize()) {
                UpkeepNavHost(
                    navController = navController,
                    modifier = Modifier.fillMaxSize(),
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = UpkeepSpacing.lg,
                            end = UpkeepSpacing.lg,
                            bottom = 96.dp,
                        ),
                )
                if (onTopLevelDestination) {
                    UpkeepExpandableFab(
                        actions = fabActions,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(UpkeepSpacing.lg),
                    )
                }
            }
        }
    }
}
