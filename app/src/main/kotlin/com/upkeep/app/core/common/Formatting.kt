package com.upkeep.app.core.common

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

/** Locale-aware clock time, so 09:00 becomes 9:00 AM where that is the convention. */
fun formatTimeOfDay(hour: Int, minute: Int): String {
    val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    return time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}

/** "ETB · Br" style label for a currency code, falling back to the bare code. */
fun currencyLabel(code: String): String = runCatching {
    val symbol = Currency.getInstance(code).getSymbol(Locale.getDefault())
    if (symbol == code) code else "$code · $symbol"
}.getOrDefault(code)

/** A short, sensible list for the currency picker. More can be added later. */
val CommonCurrencyCodes: List<String> = listOf(
    "ETB", "USD", "EUR", "GBP", "KES", "NGN", "ZAR", "INR",
    "AED", "CAD", "AUD", "CHF", "JPY", "CNY", "BRL",
)
