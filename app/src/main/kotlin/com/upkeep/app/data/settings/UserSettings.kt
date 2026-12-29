package com.upkeep.app.data.settings

import java.util.Currency
import java.util.Locale

/** Everything the user can change on the Settings screen. Backed by DataStore. */
data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val currencyCode: String = deviceCurrencyCode(),
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val onboardingCompleted: Boolean = false,
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** Falls back to USD only when the platform cannot resolve a currency for the locale. */
fun deviceCurrencyCode(): String = runCatching {
    Currency.getInstance(Locale.getDefault()).currencyCode
}.getOrDefault("USD")
