package com.upkeep.app.core.model

import java.util.Currency
import java.util.Locale

/** Everything the user can change on the Settings screen. Backed by DataStore. */
data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val currencyCode: String = deviceCurrencyCode(),
    val remindersEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val onboardingCompleted: Boolean = false,
    /**
     * Ask for a fingerprint or the device PIN before showing the library. Off by default: an
     * app that locks itself without being asked is a surprise, not a feature.
     */
    val biometricLock: Boolean = false,
    /**
     * Warranty alerts already shown, as "itemId:daysLeft". Notifications must arrive once:
     * the daily job checks the same threshold every day, so the marker is what stops a second
     * identical warning.
     */
    val warrantyNotifiedKeys: Set<String> = emptySet(),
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
