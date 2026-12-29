package com.upkeep.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.data.settings.ThemeMode
import com.upkeep.app.feature.onboarding.OnboardingScreen
import com.upkeep.app.feature.onboarding.OnboardingViewModel
import com.upkeep.app.ui.AppViewModel
import com.upkeep.app.ui.UpkeepApp
import com.upkeep.app.ui.component.UpkeepLoadingState
import com.upkeep.app.ui.theme.UpkeepTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { UpkeepRoot() }
    }
}

/**
 * Theme, loading state and the onboarding gate. Once onboarding is done the shell takes
 * over; both paths survive rotation and process death because the decisions live in
 * DataStore, not in composition.
 */
@Composable
private fun UpkeepRoot(appViewModel: AppViewModel = hiltViewModel()) {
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

                else -> UpkeepApp()
            }
        }
    }
}
