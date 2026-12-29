package com.upkeep.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.theme.UpkeepTheme
import com.upkeep.app.core.model.ThemeMode
import com.upkeep.app.core.security.AppLockGate
import com.upkeep.app.feature.onboarding.OnboardingScreen
import com.upkeep.app.feature.onboarding.OnboardingViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A FragmentActivity rather than a bare ComponentActivity: `BiometricPrompt` needs a
 * FragmentManager to survive a configuration change mid-prompt. Compose does not care which one
 * it draws into.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    /** True while a notification's tap is waiting to be honoured by the shell. */
    private val timelineRequested = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent.requestsTimeline()) timelineRequested.value = true
        setContent {
            val openTimeline by timelineRequested.collectAsState()
            UpkeepRoot(
                openTimeline = openTimeline,
                onTimelineOpened = { timelineRequested.value = false },
            )
        }
    }

    /** launchMode is singleTop, so a notification tap while the app is open lands here. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.requestsTimeline()) timelineRequested.value = true
    }
}

/** `upkeep://timeline`, the link every notification opens. */
private fun Intent?.requestsTimeline(): Boolean =
    this?.data?.scheme == "upkeep" && this.data?.host == "timeline"

/**
 * Theme, loading state and the onboarding gate. Once onboarding is done the shell takes
 * over; both paths survive rotation and process death because the decisions live in
 * DataStore, not in composition.
 */
@Composable
private fun UpkeepRoot(
    openTimeline: Boolean,
    onTimelineOpened: () -> Unit,
    appViewModel: AppViewModel = hiltViewModel(),
) {
    val uiState by appViewModel.uiState.collectAsStateWithLifecycle()
    val systemDarkTheme = isSystemInDarkTheme()
    val darkTheme = when (uiState.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDarkTheme
    }

    UpkeepTheme(darkTheme = darkTheme, dynamicColor = uiState.dynamicColor) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            when {
                uiState.isLoading -> UpkeepLoadingState()

                !uiState.onboardingCompleted -> {
                    val onboardingViewModel: OnboardingViewModel = hiltViewModel()
                    OnboardingScreen(viewModel = onboardingViewModel)
                }

                else -> AppLockGate(enabled = uiState.biometricLock) {
                    UpkeepApp(
                        openTimeline = openTimeline,
                        onTimelineOpened = onTimelineOpened,
                    )
                }
            }
        }
    }
}
