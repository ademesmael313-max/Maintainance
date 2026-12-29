package com.upkeep.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upkeep.app.core.data.SettingsRepository
import com.upkeep.app.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Drives the theme and the onboarding gate that wrap the whole app. */
data class AppUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val biometricLock: Boolean = false,
)

@HiltViewModel
class AppViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<AppUiState> = settingsRepository.settings
        .map { settings ->
            AppUiState(
                isLoading = false,
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                onboardingCompleted = settings.onboardingCompleted,
                biometricLock = settings.biometricLock,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = AppUiState(),
        )
}
