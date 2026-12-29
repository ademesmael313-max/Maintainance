package com.upkeep.app.core.design.component

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * One queue for the whole app, hosted by the shell, so an Undo offered on a detail screen
 * sits above the navigation suite rather than under the action button.
 */
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState> {
    error("No SnackbarHostState provided. Screens must be hosted inside UpkeepApp.")
}
