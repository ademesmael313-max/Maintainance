package com.upkeep.app.core.model

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Money is always stored and passed around as integer minor units plus the ISO currency
 * code it was recorded in. Never a `Double`: 0.1 + 0.2 must not decide a repair bill.
 */
data class Money(
    val amountMinor: Long,
    val currencyCode: String,
) {
    fun formatted(locale: Locale = Locale.getDefault()): String =
        formatMoney(amountMinor, currencyCode, locale)
}

/**
 * Formats minor units using the currency's own fraction digits (2 for most, 3 for e.g. KWD)
 * and the user's locale. Falls back to "CODE 1234" if the currency code is unknown.
 */
fun formatMoney(
    amountMinor: Long,
    currencyCode: String,
    locale: Locale = Locale.getDefault(),
): String = runCatching {
    val currency = Currency.getInstance(currencyCode)
    val format = NumberFormat.getCurrencyInstance(locale).apply { this.currency = currency }
    format.format(BigDecimal(amountMinor).movePointLeft(currency.defaultFractionDigits))
}.getOrDefault("$currencyCode $amountMinor")
