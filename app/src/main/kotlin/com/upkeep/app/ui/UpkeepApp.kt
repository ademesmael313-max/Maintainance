package com.upkeep.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upkeep.app.R
import com.upkeep.app.ui.component.FabAction
import com.upkeep.app.ui.component.LocalSnackbarHostState
import com.upkeep.app.ui.component.UpkeepExpandableFab
import com.upkeep.app.ui.component.rememberComingSoonAction
import com.upkeep.app.ui.icon.UpkeepIcons
import com.upkeep.app.ui.navigation.UpkeepDestination
import com.upkeep.app.ui.navigation.UpkeepNavHost
import com.upkeep.app.ui.navigation.matches
import com.upkeep.app.ui.theme.UpkeepSpacing

/**
 * The app shell: an adaptive navigation suite (bottom bar on phones, rail on tablets and
 * foldables), the shared snackbar queue, and the expanding action button.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun UpkeepApp() {
    val snackbarHostState = remember { SnackbarHostState() }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val onTopLevelDestination = UpkeepDestination.entries.any { currentDestination.matches(it) }

        val onScanReceipt = rememberComingSoonAction(R.string.action_scan_receipt)
        val onAddItem = rememberComingSoonAction(R.string.action_add_item)
        val onAddTask = rememberComingSoonAction(R.string.action_add_task)

        val fabActions = listOf(
            FabAction(
                label = stringResource(R.string.action_scan_receipt),
                icon = UpkeepIcons.Scan,
                onClick = onScanReceipt,
            ),
            FabAction(
                label = stringResource(R.string.action_add_item),
                icon = UpkeepIcons.Add,
                onClick = onAddItem,
            ),
            FabAction(
                label = stringResource(R.string.action_add_task),
                icon = UpkeepIcons.Clock,
                onClick = onAddTask,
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
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(imageVector = destination.icon, contentDescription = null)
                        },
                        label = {
                            Text(text = stringResource(destination.labelRes))
                        },
                    )
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                UpkeepNavHost(
                    navController = navController,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(UpkeepSpacing.lg),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
                ) {
                    SnackbarHost(hostState = snackbarHostState)
                    if (onTopLevelDestination) {
                        UpkeepExpandableFab(actions = fabActions)
                    }
                }
            }
        }
    }
}
