package com.upkeep.app.ui.component

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import kotlinx.coroutines.launch

/** Hoisted by the app shell so every screen and the action button share one queue. */
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState> {
    error("No SnackbarHostState provided. Screens must be hosted inside UpkeepApp.")
}

/**
 * Placeholder affordance for a feature that is still being built: it says exactly what is
 * missing rather than pretending to work. Each vertical slice replaces one of these.
 */
@Composable
fun rememberComingSoonAction(@StringRes featureLabel: Int): () -> Unit {
    val hostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val message = stringResource(R.string.snackbar_coming_soon, stringResource(featureLabel))
    return remember(hostState, scope, message) {
        { scope.launch { hostState.showSnackbar(message) } }
    }
}
