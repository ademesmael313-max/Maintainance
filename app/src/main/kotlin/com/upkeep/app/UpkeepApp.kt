package com.upkeep.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upkeep.app.core.design.component.FabAction
import com.upkeep.app.core.design.component.UpkeepExpandableFab
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.navigation.PlaceholderKind
import com.upkeep.app.navigation.PlaceholderRoute
import com.upkeep.app.navigation.UpkeepDestination
import com.upkeep.app.navigation.UpkeepNavHost
import com.upkeep.app.navigation.matches

/**
 * The app shell: an adaptive navigation suite (bottom bar on phones, rail on tablets and
 * foldables) plus the central action button that expands into the three quick actions.
 * Each quick action opens its own destination, so back always returns to where you were.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun UpkeepApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val onTopLevelDestination = UpkeepDestination.entries.any { currentDestination.matches(it) }

    val fabActions = listOf(
        FabAction(
            label = stringResource(R.string.action_scan_receipt),
            icon = UpkeepIcons.Scan,
            onClick = { navController.navigate(PlaceholderRoute(PlaceholderKind.SCAN_RECEIPT)) },
        ),
        FabAction(
            label = stringResource(R.string.action_add_item),
            icon = UpkeepIcons.Add,
            onClick = { navController.navigate(PlaceholderRoute(PlaceholderKind.ADD_ITEM)) },
        ),
        FabAction(
            label = stringResource(R.string.action_add_task),
            icon = UpkeepIcons.Clock,
            onClick = { navController.navigate(PlaceholderRoute(PlaceholderKind.ADD_TASK)) },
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
        Box(modifier = Modifier.fillMaxSize()) {
            UpkeepNavHost(
                navController = navController,
                modifier = Modifier.fillMaxSize(),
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
