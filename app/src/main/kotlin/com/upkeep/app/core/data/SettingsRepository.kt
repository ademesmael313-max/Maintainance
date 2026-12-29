package com.upkeep.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.upkeep.app.core.model.ThemeMode
import com.upkeep.app.core.model.UserSettings
import com.upkeep.app.core.model.deviceCurrencyCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "upkeep_settings",
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val settings: Flow<UserSettings> = context.settingsDataStore.data
        .catch { error ->
            // A corrupted file must never crash the app: fall back to defaults.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            UserSettings(
                themeMode = preferences[Keys.THEME_MODE].toThemeMode(),
                dynamicColor = preferences[Keys.DYNAMIC_COLOR] ?: true,
                currencyCode = preferences[Keys.CURRENCY_CODE] ?: deviceCurrencyCode(),
                remindersEnabled = preferences[Keys.REMINDERS_ENABLED] ?: true,
                reminderHour = preferences[Keys.REMINDER_HOUR] ?: 9,
                reminderMinute = preferences[Keys.REMINDER_MINUTE] ?: 0,
                onboardingCompleted = preferences[Keys.ONBOARDING_COMPLETED] ?: false,
                biometricLock = preferences[Keys.BIOMETRIC_LOCK] ?: false,
                warrantyNotifiedKeys = preferences[Keys.WARRANTY_NOTIFIED] ?: emptySet(),
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setCurrencyCode(code: String) {
        context.settingsDataStore.edit { it[Keys.CURRENCY_CODE] = code }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    /**
     * Records warranty warnings that have been posted. The set is capped so it cannot grow
     * without bound; old keys for deleted items are dropped by the cap rather than by a sweep.
     */
    suspend fun addWarrantyNotified(keys: Set<String>) {
        if (keys.isEmpty()) return
        context.settingsDataStore.edit { preferences ->
            val existing = preferences[Keys.WARRANTY_NOTIFIED] ?: emptySet()
            val merged = existing + keys
            preferences[Keys.WARRANTY_NOTIFIED] = if (merged.size > MAX_WARRANTY_KEYS) {
                keys
            } else {
                merged
            }
        }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            preferences[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    private fun String?.toThemeMode(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == this } ?: ThemeMode.SYSTEM

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val WARRANTY_NOTIFIED = stringSetPreferencesKey("warranty_notified")
    }

    private companion object {
        /** Enough for a hundred items at both thresholds. */
        const val MAX_WARRANTY_KEYS = 200
    }
}
